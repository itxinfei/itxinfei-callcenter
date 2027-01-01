package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.core.date.DateUtil;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRecordTranscriptDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 语音留言自动建单：外呼 AMD 判机器应答（答录机/信箱）且录音转写出文本后，把留言建成跟进工单。
 *
 * <p>为什么挂在转写完成而不是挂机事件：AMD=机器只说明「电话被机器接了」，
 * 有没有实际留言、留了什么，要等 ASR 文本出来才知道。空提示音的答录机不建单，避免刷垃圾工单。</p>
 *
 * <p>触发两条路：转写成功时实时触发（主路径）+ 定时补偿扫描（兜住进程重启、线程池拒绝、漏触发）。
 * 租户上下文：实时路径已处于目标租户；补偿扫描用 {@link TenantBroker#noneAs} 读、再按通话租户 {@code applyAs} 建单。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoicemailTicketService {

    /** AMD 判定为机器（答录机/传真/信箱），与 call_info.amd_status 存值一致 */
    private static final String AMD_MACHINE = "MACHINE";
    /** 转写状态成功，与 RecordTranscriptServiceImpl 口径一致 */
    private static final int STATUS_SUCCESS = 1;

    private final CallInfoDao callInfoDao;
    private final CallRecordTranscriptDao transcriptDao;
    private final CallTicketService callTicketService;

    /** 自动建单总开关，默认关：没有真实 AMD/转写数据时不开，避免演示或测试环境刷单 */
    @Value("${itxinfei-callcenter.voicemail.auto-ticket-enabled:false}")
    private boolean autoTicketEnabled;
    /** 补偿扫描回看小时数 */
    @Value("${itxinfei-callcenter.voicemail.scan-hours:24}")
    private int scanHours;
    /** 单次补偿扫描限量的通话条数 */
    @Value("${itxinfei-callcenter.voicemail.scan-limit:50}")
    private int scanLimit;

    /**
     * 转写完成时调用（已处于目标通话的租户上下文）。机器应答且有留言文本才建单，其余情况安静跳过。
     *
     * @return true 表示本次建单成功；false 表示未命中条件、已建过或开关关闭
     */
    public boolean tryCreate(Long callId) {
        if (!autoTicketEnabled || Fc.isNull(callId)) {
            return false;
        }
        CallInfoDO call = callInfoDao.getById(callId);
        if (call == null) {
            return false;
        }
        if (!isMachineAnswer(call)) {
            return false;
        }
        String text = latestText(callId);
        if (Fc.isBlank(text)) {
            log.info("[Voicemail] 机器应答但无留言文本，不建单==>>callId={}", callId);
            return false;
        }
        CallTicketDO ticket = callTicketService.createFromVoicemail(call.getLinkedId(), call.getPhone(), text);
        if (ticket != null) {
            log.info("[Voicemail] 语音留言自动建单==>>callId={}, linkedId={}, ticket={}",
                    callId, call.getLinkedId(), ticket.getTicketNo());
            return true;
        }
        return false;
    }

    /**
     * 补偿扫描：把回看窗口内机器应答、还没建单的通话重新走一遍 {@link #tryCreate}。
     * 内部逐条幂等，重复扫不会重复建单；异常逐条吞掉，一条坏数据不拖垮整轮。
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.voicemail.scan-interval-ms:300000}",
            initialDelayString = "${itxinfei-callcenter.voicemail.scan-initial-ms:120000}")
    @SchedulerLock(name = "VoicemailTicketService#scanPending")
    public void scanPending() {
        if (!autoTicketEnabled) {
            return;
        }
        Date from = DateUtil.offsetHour(new Date(), -scanHours);
        List<CallInfoDO> calls = TenantBroker.noneAs(() ->
                callInfoDao.list(QueryWrapper.create()
                        .and("(amd_status = ? or hangup_state = ?)", AMD_MACHINE, CallHangStateEnum.MACHINE.getValue())
                        .ge(CallInfoDO::getCallTime, from)
                        .orderBy(CallInfoDO::getCallTime, false)
                        .limit(scanLimit)));
        int created = 0;
        for (CallInfoDO call : calls) {
            try {
                if (TenantBroker.applyAs(call.getTenantCode(), tenant -> tryCreate(call.getId()))) {
                    created++;
                }
            } catch (Exception exception) {
                log.warn("[Voicemail] 补偿建单失败==>>callId={}, error={}", call.getId(), exception.getMessage());
            }
        }
        if (created > 0) {
            log.info("[Voicemail] 补偿扫描==>>命中={}, 建单={}", calls.size(), created);
        }
    }

    /**
     * 机器应答判定：AMD 结果或挂机结果任一为 MACHINE 即算。
     *
     * <p>为什么取或：两个字段来源不同——{@code amd_status} 由 AMD 检测写入，{@code hangup_state} 由挂机事件回写，
     * 历史数据可能出现只有一边的情况（AMD 判机器但线路商报了正常挂机，或反之）。</p>
     */
    static boolean isMachineAnswer(CallInfoDO call) {
        if (call == null) {
            return false;
        }
        return AMD_MACHINE.equalsIgnoreCase(call.getAmdStatus())
                || call.getHangupState() == CallHangStateEnum.MACHINE;
    }

    /**
     * 该通话所有成功转写段拼接成的全文（多段按时间正序）；没有成功转写返回 null。
     */
    private String latestText(Long callId) {
        List<CallRecordTranscriptDO> rows = transcriptDao.list(QueryWrapper.create()
                .eq(CallRecordTranscriptDO::getCallId, String.valueOf(callId))
                .eq(CallRecordTranscriptDO::getStatus, STATUS_SUCCESS)
                .orderBy(CallRecordTranscriptDO::getCreateTime, true));
        StringBuilder sb = new StringBuilder();
        for (CallRecordTranscriptDO row : rows) {
            if (Fc.isNotBlank(row.getTextContent())) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(row.getTextContent());
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }
}
