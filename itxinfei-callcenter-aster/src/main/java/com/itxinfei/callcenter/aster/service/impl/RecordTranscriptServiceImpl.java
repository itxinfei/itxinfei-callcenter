package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRecordTranscriptDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrTranscriptVO;
import com.itxinfei.callcenter.aster.service.IRecordTranscriptService;
import com.itxinfei.callcenter.aster.service.ICallQualityService;
import com.itxinfei.callcenter.aster.service.support.CallEventPublisher;
import com.itxinfei.callcenter.aster.service.support.VoicemailTicketService;
import com.itxinfei.callcenter.aster.tripartite.dashscope.DashScopeQwenAsrClient;
import com.itxinfei.callcenter.aster.tripartite.property.DashScopeProperty;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 录音转写文本服务实现。
 *
 * <p>触发点在 {@link CallInfoServiceImpl#saveFile}：录音回写成功后调 {@link #trigger}，
 * 由独立的 {@code transcribeExecutor} 池执行，转写耗时约等于音频时长，不能挤占录音回写的短任务池。</p>
 *
 * <p>租户上下文：本服务的异步线程没有租户，先用 {@link TenantBroker#noneAs} 读主表拿 tenantCode，
 * 再 {@link TenantBroker#runAs} 包裹落库，避免多租户插件把行写到错误租户或查不到。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecordTranscriptServiceImpl extends BaseServiceImpl<com.itxinfei.callcenter.aster.dbs.dao.realtime.mapper.CallRecordTranscriptMapper, CallRecordTranscriptDO>
        implements IRecordTranscriptService {

    /** 转写引擎标识，与建表默认值一致 */
    private static final String ENGINE = "dashscope-qwen-asr";
    /** 状态：待转写 */
    private static final int STATUS_WAIT = 0;
    /** 状态：成功 */
    private static final int STATUS_SUCCESS = 1;
    /** 状态：失败 */
    private static final int STATUS_FAIL = 2;

    private final CallRecordTranscriptDao transcriptDao;
    private final CallInfoDao callInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    private final FileClient fileClient;
    private final DashScopeProperty dashScopeProperty;
    private final ICallQualityService callQualityService;
    private final VoicemailTicketService voicemailTicketService;
    /** 转写完成后发布 webhook 事件，业务系统据此拉取文本 */
    private final CallEventPublisher callEventPublisher;

    /** ASR 未配置的提示只打一次，避免每通电话刷屏 */
    private final AtomicBoolean asrUnconfiguredWarned = new AtomicBoolean(false);

    /** 补偿扫描总开关 */
    @Value("${itxinfei-callcenter.transcript.compensate.enabled:true}")
    private boolean compensateEnabled;
    /** 自动补偿的最大重试次数（不含首次），超过后只剩人工重试入口 */
    @Value("${itxinfei-callcenter.transcript.compensate.max-retry:3}")
    private int maxRetry;
    /** 单次扫描最多触发的条数，防止积压时集中打爆 ASR */
    @Value("${itxinfei-callcenter.transcript.compensate.batch-limit:20}")
    private int batchLimit;
    /** 距上次尝试的最小间隔（分钟），刚失败的记录不当场重打 */
    @Value("${itxinfei-callcenter.transcript.compensate.min-interval-minutes:2}")
    private long minIntervalMinutes;

    @Override
    @Async("transcribeExecutor")
    public void trigger(Long callId, Long fileId) {
        if (Fc.isNull(callId) || Fc.isNull(fileId)) {
            return;
        }
        CallInfoDO call = TenantBroker.noneAs(() -> callInfoDao.getById(callId));
        if (call == null) {
            log.warn("[Transcript] 通话记录不存在，跳过转写==>>callId={}, fileId={}", callId, fileId);
            return;
        }
        TenantBroker.runAs(call.getTenantCode(), t -> transcribe(callId, fileId));
    }

    @Override
    public List<CdrTranscriptVO> listByCallId(Long callId) {
        return listEntities(callId).stream().map(this::toVO).toList();
    }

    /** 转写记录实体查询：内部链路（重试）需要 DO，出参链路只给 VO */
    private List<CallRecordTranscriptDO> listEntities(Long callId) {
        if (Fc.isNull(callId)) {
            return List.of();
        }
        // 调用方需处于目标租户上下文（Controller 登录租户 / retry 同上下文）
        return transcriptDao.list(QueryWrapper.create()
                .eq(CallRecordTranscriptDO::getCallId, String.valueOf(callId))
                .orderBy(CallRecordTranscriptDO::getCreateTime, true));
    }

    /** DO → 转写出参 VO：只带页面字段，基类内部字段不出网 */
    private CdrTranscriptVO toVO(CallRecordTranscriptDO row) {
        CdrTranscriptVO vo = new CdrTranscriptVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    @Override
    public boolean retry(Long callId) {
        List<CallRecordTranscriptDO> rows = listEntities(callId);
        if (rows.isEmpty()) {
            log.warn("[Transcript] 该通话没有可重试的转写记录==>>callId={}", callId);
            return false;
        }
        boolean allSuccess = true;
        for (CallRecordTranscriptDO row : rows) {
            if (STATUS_SUCCESS == safeStatus(row.getStatus())) {
                continue;
            }
            if (!NumberUtil.isNumber(row.getFileId())) {
                log.warn("[Transcript] 转写记录缺录音文件ID，跳过==>>callId={}, fileId={}", callId, row.getFileId());
                allSuccess = false;
                continue;
            }
            transcribe(callId, Long.valueOf(row.getFileId()));
            CallRecordTranscriptDO latest = transcriptDao.getOneByField(CallRecordTranscriptDO::getFileId, row.getFileId());
            if (latest == null || STATUS_SUCCESS != safeStatus(latest.getStatus())) {
                allSuccess = false;
            }
        }
        return allSuccess;
    }

    /**
     * 只负责查出待补偿记录，逐条触发交给调用方（定时任务）——见接口注释里的自调用说明。
     */
    @Override
    public List<CallRecordTranscriptDO> listCompensable() {
        // 没配 ASR key 时补偿扫描纯属空转：查出来的行逐条触发也会被 transcribe 拦下，
        // 还会反复刷新 update_time，这里直接不扫
        if (!compensateEnabled || Fc.isBlank(dashScopeProperty.getApiKey())) {
            return List.of();
        }
        // update_time 即最后一次尝试时间（成功/失败都会刷新），用它做最小重试间隔
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(minIntervalMinutes);
        return TenantBroker.noneAs(() ->
                transcriptDao.list(QueryWrapper.create()
                        .in(CallRecordTranscriptDO::getStatus, STATUS_WAIT, STATUS_FAIL)
                        .lt(CallRecordTranscriptDO::getRetryCount, maxRetry)
                        .lt(CallRecordTranscriptDO::getUpdateTime, threshold)
                        .orderBy(CallRecordTranscriptDO::getCreateTime, true)
                        .limit(batchLimit)));
    }

    /**
     * 执行一次转写并落库。调用方需已处于目标通话的租户上下文（{@link #trigger}）或已登录租户（Controller 手动重试）。
     */
    private void transcribe(Long callId, Long fileId) {
        String callIdStr = String.valueOf(callId);
        // 没配 ASR key 就别往下走：以前拿空 key 去连 WebSocket，连接被拒后只会抛
        // 「conversation is already closed!」，还落一条失败记录给补偿任务重试 3 轮，
        // 后台看到的全是看不懂的失败。未配置属于「功能没开」，跳过即可，也不落脏记录
        if (Fc.isBlank(dashScopeProperty.getApiKey())) {
            if (asrUnconfiguredWarned.compareAndSet(false, true)) {
                log.warn("[Transcript] 未配置 DashScope ASR api-key（IVR_DASHSCOPE_API_KEY / DASHSCOPE_API_KEY），"
                        + "录音转写功能关闭，本次及后续通话跳过；配置 key 后新通话自动恢复");
            }
            return;
        }
        // 判重按录音文件：一通通话可能有主录音 + 多个转接段，每段各自一行、各自幂等
        CallRecordTranscriptDO exist = transcriptDao.getOneByField(CallRecordTranscriptDO::getFileId, String.valueOf(fileId));
        if (exist != null && STATUS_SUCCESS == safeStatus(exist.getStatus())) {
            log.info("[Transcript] 该录音已转写过，跳过==>>callId={}, fileId={}", callId, fileId);
            return;
        }
        // 智能体/AI 链路的对话文本在通话过程中就落进了 call_info_detail，不需要再花 ASR 的钱
        if (hasMessageText(callId)) {
            log.info("[Transcript] 该通话已有对话文本，无需录音转写==>>callId={}", callId);
            return;
        }
        // 已有记录且未成功才计数：本次是手动重试或补偿重试，累计次数给补偿任务做上限控制
        if (exist != null) {
            exist.setRetryCount(nextRetry(exist));
            // update_time 是补偿任务的最小重试间隔依据，不刷新会让失败行每轮都被重新触发
            exist.setUpdateTime(LocalDateTime.now());
            transcriptDao.updateById(exist);
        }

        long begin = System.currentTimeMillis();
        try {
            R<FileDTO> file = fileClient.getFileDetail(fileId);
            byte[] audio = file != null && file.isStatus() && file.getData() != null ? file.getData().getContent() : null;
            if (audio == null || audio.length == 0) {
                markFail(exist, callIdStr, fileId, "录音文件读取失败");
                log.warn("[Transcript] 录音文件读取失败==>>callId={}, fileId={}", callId, fileId);
                return;
            }

            int duration = wavDurationSeconds(audio);
            DashScopeQwenAsrClient client = new DashScopeQwenAsrClient(dashScopeProperty);
            DashScopeQwenAsrClient.TranscribeResult result = client.transcribe(new ByteArrayInputStream(audio));
            long cost = System.currentTimeMillis() - begin;

            if (Fc.isBlank(result.text())) {
                markFail(exist, callIdStr, fileId, "ASR 返回空文本");
                log.warn("[Transcript] ASR 返回空文本==>>callId={}, fileId={}", callId, fileId);
                return;
            }

            CallRecordTranscriptDO row = exist == null ? new CallRecordTranscriptDO() : exist;
            row.setCallId(callIdStr);
            row.setFileId(String.valueOf(fileId));
            row.setEngine(ENGINE);
            row.setStatus(STATUS_SUCCESS);
            row.setTextContent(result.text());
            row.setSentenceCount(result.sentenceCount());
            row.setDurationSeconds(duration);
            row.setCostMs(cost);
            row.setErrorMsg(null);
            persist(row);
            log.info("[Transcript] 转写完成==>>callId={}, fileId={}, 句数={}, 字数={}, 时长={}s, 耗时={}ms",
                    callId, fileId, result.sentenceCount(), result.text().length(), duration, cost);
            // 文本已落库，通知订阅方；异步线程当前处于本通话租户上下文，取不到时兜底主租户
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("callId", callId);
            data.put("fileId", fileId);
            data.put("engine", ENGINE);
            data.put("durationSeconds", duration);
            data.put("sentenceCount", result.sentenceCount());
            data.put("textLength", result.text().length());
            data.put("costMs", cost);
            String tenantCode = StrUtil.blankToDefault(TenantContextHolder.getTenantCode(), "000000");
            callEventPublisher.publish("call.transcript.ready", tenantCode, data);
            // 人工通话没有 realtime 收尾入口，转写完成后在这里补一次自动质检触发（内部按设置判断 source）
            triggerQuality(callId);
            // 机器应答（答录机/信箱）的留言转出来后自动建跟进单；开关关闭时内部直接返回，异常不影响转写主流程
            tryCreateVoicemailTicket(callId);
        } catch (Exception e) {
            log.error("[Transcript] 转写异常==>>callId={}, fileId={}", callId, fileId, e);
            markFail(exist, callIdStr, fileId, e.getMessage());
        }
    }

    /**
     * 该通话是否已有 AI 实时对话文本（用户/客服消息）。
     * <p>只凭 TRANSFER（转接通知）跳过会导致转人工后的坐席段文本丢失——坐席段不写明细、只有录音里有，
     * 所以这里只认用户/客服消息类型；人工坐席通话没有明细行，正常走录音转写。</p>
     */
    private boolean hasMessageText(Long callId) {
        return callInfoDetailDao.existsAiText(callId);
    }

    /**
     * 触发自动质检：仅转写成功的通话会走到这里。
     * <p>质检设置 source=TEXT 时该通话没有对话明细会被内部拦下，不会产生垃圾记录。</p>
     */
    private void triggerQuality(Long callId) {
        try {
            CallInfoDO call = callInfoDao.getById(callId);
            if (call != null) {
                callQualityService.triggerAutoInspect(call);
            }
        } catch (Exception e) {
            log.warn("[Transcript] 触发自动质检失败==>>callId={}, error={}", callId, e.getMessage());
        }
    }

    /**
     * 触发语音留言自动建单：仅机器应答且转写出文本才会建单，开关关闭或无留言时内部安静跳过。
     */
    private void tryCreateVoicemailTicket(Long callId) {
        try {
            voicemailTicketService.tryCreate(callId);
        } catch (Exception e) {
            log.warn("[Transcript] 触发语音留言建单失败==>>callId={}, error={}", callId, e.getMessage());
        }
    }

    private void markFail(CallRecordTranscriptDO exist, String callId, Long fileId, String message) {
        CallRecordTranscriptDO row = exist == null ? new CallRecordTranscriptDO() : exist;
        row.setCallId(callId);
        row.setFileId(String.valueOf(fileId));
        row.setEngine(ENGINE);
        row.setStatus(STATUS_FAIL);
        row.setErrorMsg(StrUtil.maxLength(message, 500));
        // 失败也要刷新 update_time：既是补偿间隔依据，也让前台「更新于」能反映这次重试
        row.setUpdateTime(LocalDateTime.now());
        persist(row);
    }

    private void persist(CallRecordTranscriptDO row) {
        if (Fc.isNull(row.getId())) {
            row.setStatus(row.getStatus() == null ? STATUS_WAIT : row.getStatus());
            try {
                transcriptDao.save(row);
                return;
            } catch (DuplicateKeyException e) {
                // file_id 有唯一键 uk_itxinfei-callcenter_transcript_file：重复上传/补传并发触发时另一个线程已插入同一录音，改为更新
                log.info("[Transcript] 转写记录已存在，改为更新==>>callId={}, fileId={}", row.getCallId(), row.getFileId());
            }
        }
        // 并发兜底按录音文件定位：一通通话可能有多段录音（主录音 + 转接段），按 callId 会拿错行
        CallRecordTranscriptDO exist = transcriptDao.getOneByField(CallRecordTranscriptDO::getFileId, row.getFileId());
        if (exist == null) {
            transcriptDao.save(row);
            return;
        }
        row.setId(exist.getId());
        // 成功路径同样刷新 update_time，与失败口径一致
        row.setUpdateTime(LocalDateTime.now());
        transcriptDao.updateById(row);
    }

    private int safeStatus(Integer status) {
        return status == null ? STATUS_WAIT : status;
    }

    private int nextRetry(CallRecordTranscriptDO row) {
        return (row.getRetryCount() == null ? 0 : row.getRetryCount()) + 1;
    }

    /**
     * 从 WAV 头解析音频时长（秒）：遍历 RIFF chunk 取 fmt 的字节率与 data 长度。
     * 解析不出来时返回 0，不影响转写本身。
     */
    private int wavDurationSeconds(byte[] data) {
        if (data == null || data.length < 44) {
            return 0;
        }
        try {
            int byteRate = 0;
            int dataSize = 0;
            int pos = 12;
            while (pos + 8 <= data.length) {
                String id = new String(data, pos, 4, StandardCharsets.US_ASCII);
                int size = leInt(data, pos + 4);
                if ("fmt ".equals(id) && pos + 24 <= data.length) {
                    int channels = leShort(data, pos + 10);
                    int sampleRate = leInt(data, pos + 12);
                    byteRate = leInt(data, pos + 16);
                    if (byteRate <= 0 && sampleRate > 0 && channels > 0) {
                        byteRate = sampleRate * channels * Math.max(leShort(data, pos + 22), 1) / 8;
                    }
                } else if ("data".equals(id)) {
                    dataSize = Math.min(size, data.length - pos - 8);
                }
                pos += 8 + size + (size & 1);
            }
            if (dataSize <= 0) {
                dataSize = Math.max(0, data.length - 44);
            }
            if (byteRate <= 0) {
                Integer optionRate = dashScopeProperty.getAsrOption().getSampleRate();
                byteRate = Math.max(optionRate == null ? 8000 : optionRate, 1) * 2;
            }
            return (int) Math.round(dataSize * 1.0d / byteRate);
        } catch (Exception e) {
            log.warn("[Transcript] WAV 时长解析失败，记 0==>>{}", e.getMessage());
            return 0;
        }
    }

    private static int leShort(byte[] b, int i) {
        return (b[i] & 0xFF) | ((b[i + 1] & 0xFF) << 8);
    }

    private static int leInt(byte[] b, int i) {
        return (b[i] & 0xFF) | ((b[i + 1] & 0xFF) << 8) | ((b[i + 2] & 0xFF) << 16) | ((b[i + 3] & 0xFF) << 24);
    }
}
