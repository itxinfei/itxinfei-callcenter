package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.thread.ThreadUtil;
import com.itxinfei.callcenter.aster.utils.AsteriskChannelName;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.service.support.CallCustomerService;
import com.itxinfei.callcenter.aster.service.support.AmdDetector;
import com.itxinfei.callcenter.aster.service.support.CallEventPublisher;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Date;

/**
 * 通话记录骨架：接通时落一条占位记录，挂断时补齐收尾字段。
 * <p>
 * 只做 AI 实时通话这一条链路的最小可用记录，字段口径与 {@code call_info} 现有历史数据一致：
 * <ul>
 *   <li>{@code linked_id} 存 Asterisk uniqueid，详情/录音/质检都按它回查；</li>
 *   <li>{@code file_id} 先写 MixMonitor 的录音标识，录音回传后由
 *       {@link CallInfoServiceImpl#saveFile(Long, String)} 按该标识换成真实文件ID。</li>
 * </ul>
 * 落库失败先短重试挡瞬时故障，仍失败则 error 告警并放弃本次记录，绝不让通话因为写记录而中断。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallRecordRecorder {

    /** 机器人侧结束通话时写入的挂断方标识，与历史数据口径一致 */
    private static final String HANGUP_BY_ROBOT = "robot";
    /** 坐席侧结束通话时写入的挂断方标识 */
    private static final String HANGUP_BY_AGENT = "agent";

    /** 话单写库最大尝试次数与重试间隔：只挡瞬时故障（连接池耗尽/死锁回滚），不无限重试拖住通话线程 */
    private static final int CDR_WRITE_ATTEMPTS = 3;
    private static final long CDR_WRITE_RETRY_INTERVAL_MS = 200L;

    private final CallInfoDao callInfoDao;
    /** 转人工成功后写转接记录，后台「通话记录-转接记录」靠它实时可见 */
    private final CallTransferInfoDao callTransferInfoDao;
    private final CallEventPublisher callEventPublisher;
    /** 挂机后异步生成 AI 摘要，失败不影响通话落库 */
    private final com.itxinfei.callcenter.aster.service.ICallSummaryService callSummaryService;
    /** 接通过后自动补客户档案，坐席不用再切页登记 */
    private final CallCustomerService callCustomerService;

    /**
     * 通话接通：落占位记录。
     *
     * @param support AGI 通道
     * @param ivrId   智能体ID（undefined 时允许为空）
     * @return 占位记录；落库失败返回 null，后续 finish 直接跳过
     */
    public CallInfoDO begin(AgiSupport support, Long ivrId) {
        try {
            Date now = DateUtil.date();
            int callTypeValue = Fc.toInt(support.getCallType(), CallTypeEnum.IN.getValue());
            CallInfoDO call = new CallInfoDO()
                    .setType(CallTypeEnum.valueOf(callTypeValue))
                    .setPhone(resolveContactPhone(support, callTypeValue))
                    .setContext(resolveCalledDid(support, callTypeValue))
                    .setIvrId(ivrId)
                    .setLinkedId(support.getUniqueId())
                    .setChannelName(channelName(support))
                    .setChannelLine(channelLine(support))
                    .setState(CallStateEnum.ANSWER)
                    .setIsTransfer(Boolean.FALSE)
                    .setCallTime(now)
                    .setAnswerTime(now)
                    .setFileId(recordId(support));
            saveWithRetry(call);
            log.info("[Cdr] 通话开始落库==>>uniqueid={}, phone={}, agent={}, recordId={}",
                    support.getUniqueId(), PhoneMasker.mask(call.getPhone()), ivrId, call.getFileId());
            callEventPublisher.publish("call.begin", call.getTenantCode(), call);
            return call;
        } catch (Exception e) {
            // 话单丢失属严重事件：重试仍失败必须 error 级告警，不能只 warn 了事
            log.error("[Cdr] 通话开始记录落库失败(重试{}次)，本次通话不写记录==>>uniqueid={}, error={}",
                    CDR_WRITE_ATTEMPTS, uniqueIdQuietly(support), e.toString(), e);
            return null;
        }
    }

    /**
     * 通话结束：补挂断时间、挂断状态与挂断方。
     *
     * @param call    {@link #begin} 返回的占位记录，可为 null
     * @param transfer 是否转人工
     * @param extension 转人工时的最后一个坐席分机，未转接传 null
     */
    public void finish(CallInfoDO call, boolean transfer, String extension) {
        finish(call, transfer, extension, null);
    }

    /**
     * 通话结束收尾。
     *
     * @param call         通话记录
     * @param transfer     是否已转人工成功（TransferGranter 写在通道缓存里的标记）
     * @param extension    接听的坐席分机
     * @param transferTime 坐席接起的时刻，取不到传 null
     */
    public void finish(CallInfoDO call, boolean transfer, String extension, Date transferTime) {
        if (call == null) {
            return;
        }
        try {
            // AMD 已判机器应答时保留 MACHINE 口径：电话接通了但没跟真人说上话，
            // 统计与重呼都按未触达处理，不能被 Asterisk 的正常挂机原因覆盖成 1000
            call.setHangupTime(DateUtil.date())
                    .setState(CallStateEnum.HANG)
                    .setHangupUser(HANGUP_BY_ROBOT)
                    .setIsTransfer(transfer);
            // AMD 判机器应答固定记 MACHINE；否则尊重调用方按分派结果预设的挂断状态
            // （如进队列排队到超时、坐席全部不可达，调用方已标 UN_ANSWER），没预设才记正常挂机
            if (AmdDetector.isMachine(call.getAmdStatus())) {
                call.setHangupState(CallHangStateEnum.MACHINE);
            } else if (call.getHangupState() == null) {
                call.setHangupState(CallHangStateEnum.NORMALLY);
            }
            if (Fc.isNotBlank(extension)) {
                // 转人工坐席、呼入直转坐席、呼入进队列都写这里：话单的 extension 就是最后接听的人
                call.setExtension(extension);
            }
            updateWithRetry(call);
            if (transfer && Fc.isNotBlank(extension)) {
                saveTransfer(call, extension, transferTime);
            }
            log.info("[Cdr] 通话结束落库==>>uniqueid={}, transfer={}, hangupTime={}",
                    call.getLinkedId(), transfer, call.getHangupTime());
            callEventPublisher.publish("call.hangup", call.getTenantCode(), call);
            callSummaryService.generateOnHangup(call.getId());
            autoCreateCustomer(call);
        } catch (Exception e) {
            log.error("[Cdr] 通话结束记录更新失败(重试{}次)==>>linkedId={}, error={}",
                    CDR_WRITE_ATTEMPTS, call.getLinkedId(), e.toString(), e);
        }
    }

    /**
     * 转人工成功后立刻落一条转接记录。
     * <p>
     * 不能只等 CDR 回捞：Asterisk 的 cdr_odbc 实测不会记录队列成员腿
     * （queue_log 里有 CONNECT 和坐席腿 uniqueid，cdr 表里却查不到），
     * 回捞按坐席腿 uniqueid 去重永远补不出来，后台「通话记录-转接记录」就一直空着。
     * 这里按 AGI 侧的转接时刻兜住主路径，回捞仍作兜底（见 {@code CdrRecoveryService}）。
     */
    private void saveTransfer(CallInfoDO call, String extension, Date transferTime) {
        try {
            Date time = transferTime == null ? call.getAnswerTime() : transferTime;
            callTransferInfoDao.save(new CallTransferInfoDO()
                    .setCallInfoId(call.getId())
                    .setExtension(extension)
                    .setState(CallStateEnum.HANG)
                    .setHangupState(call.getHangupState())
                    .setHangupCause(call.getHangupCause())
                    .setReadyTime(time)
                    .setAnswerTime(time)
                    .setHangupTime(call.getHangupTime()));
            log.info("[Cdr] 转接记录落库==>>callInfoId={}, extension={}, answer={}",
                    call.getId(), extension, time);
        } catch (Exception e) {
            log.warn("[Cdr] 转接记录落库失败==>>callInfoId={}, extension={}, error={}",
                    call.getId(), extension, e.toString(), e);
        }
    }

    /**
     * 外呼：拨号前先落一条响铃态记录，挂机后由 {@link #finishOutbound} 补齐接听时间和挂断原因。
     *
     * <p>外呼链路（outbound-dialer → callout.agi）以前完全不落库，导致外呼的通话记录、
     * 质检、报表全部缺失，录音回传也因为没有关联记录而变成孤儿对象。这里补上骨架。</p>
     *
     * @param support    AGI 通道（坐席通道）
     * @param phone      被叫号码，取不到时传 null
     * @param extension  发起外呼的坐席分机
     * @param endpoint   线路，用来记 channel_line；线路不存在时传 null
     * @return 占位记录；落库失败返回 null
     */
    public CallInfoDO beginOutbound(AgiSupport support, String phone, String extension, EndpointsDO endpoint) {
        try {
            // 号码和分机只留可拨/可分机识别的字符，避免把 Local 通道那种 "xxx@context" 名字写进业务字段
            String cleanPhone = Fc.isBlank(phone) ? null : phone.replaceAll("[^0-9*#+]", "");
            // 网页拨号的端点叫 3001web，话单里仍要记成坐席分机 3001，否则按坐席统计会漏掉网页端
            String seatExtension = seatExtension(extension);
            String cleanExtension = !NumberRules.isExtension(seatExtension) ? null : seatExtension.trim();
            CallInfoDO call = new CallInfoDO()
                    .setType(CallTypeEnum.OUT)
                    .setOutType(outTypeOf(extension))
                    .setPhone(Fc.isBlank(cleanPhone) ? null : cleanPhone)
                    .setExtension(cleanExtension)
                    .setLinkedId(safeUniqueId(support))
                    .setChannelName(channelName(support))
                    .setChannelLine(endpoint == null ? null : endpoint.getId())
                    .setState(CallStateEnum.RING)
                    .setIsTransfer(Boolean.FALSE)
                    .setCallTime(DateUtil.date())
                    .setFileId(recordId(support));
            // 同一通呼叫可能已被点击外呼链路（AMI Originate 事件 → CallControlRecordRecorder）写过一条：
            // AGI 只是它的第二条写入路径，各写各的就会出现「一通电话两条话单」（O-T56-01）。
            // 按 uniqueid 命中既有记录就复用并补齐空字段，不再新增
            CallInfoDO existing = findByLinkedId(call.getLinkedId());
            if (existing != null) {
                CallInfoDO patch = mergeInto(existing, call);
                if (patch != null) {
                    // 只写补进去的列（patch 仅含 id + 非空值），不做全量覆盖，避免踩掉另一条链路刚写的收尾字段
                    updateWithRetry(patch);
                }
                log.info("[Cdr] 外呼话单已由点击外呼链路落库，复用不新增==>>uniqueid={}, id={}",
                        existing.getLinkedId(), existing.getId());
                return existing;
            }
            saveWithRetry(call);
            log.info("[Cdr] 外呼开始落库==>>uniqueid={}, phone={}, seat={}, recordId={}",
                    call.getLinkedId(), PhoneMasker.mask(call.getPhone()), cleanExtension, call.getFileId());
            callEventPublisher.publish("call.begin", call.getTenantCode(), call);
            return call;
        } catch (Exception e) {
            log.error("[Cdr] 外呼开始记录落库失败(重试{}次)，本次外呼不写记录==>>phone={}, error={}",
                    CDR_WRITE_ATTEMPTS, PhoneMasker.mask(phone), e.toString(), e);
            return null;
        }
    }

    /**
     * 按 uniqueid 查既有话单（点击外呼链路先落的那条）。
     * <p>查重失败只告警、返回 null 按新记录写：查重是防重复，不能让它把通话本身带崩。</p>
     */
    private CallInfoDO findByLinkedId(String linkedId) {
        if (Fc.isBlank(linkedId)) {
            return null;
        }
        try {
            return callInfoDao.getByLinkedId(linkedId);
        } catch (Exception exception) {
            log.warn("[Cdr] 按 uniqueid 查询既有话单失败，本次按新记录写==>>uniqueid={}, error={}",
                    linkedId, exception.toString());
            return null;
        }
    }

    /**
     * 既有话单补齐空字段，返回需要落库的增量；没补任何字段返回 null。
     * <p>只填空、不覆盖已写值：先到者为准，两条链路谁先落库谁定口径，避免互相踩。
     * channel_line（外呼线路）只有本侧拿得到，是最主要的补充项。</p>
     */
    private CallInfoDO mergeInto(CallInfoDO existing, CallInfoDO incoming) {
        CallInfoDO patch = new CallInfoDO().setId(existing.getId());
        boolean changed = false;
        if (Fc.isBlank(existing.getPhone()) && Fc.isNotBlank(incoming.getPhone())) {
            existing.setPhone(incoming.getPhone());
            patch.setPhone(incoming.getPhone());
            changed = true;
        }
        if (Fc.isBlank(existing.getExtension()) && Fc.isNotBlank(incoming.getExtension())) {
            existing.setExtension(incoming.getExtension());
            patch.setExtension(incoming.getExtension());
            changed = true;
        }
        if (Fc.isBlank(existing.getChannelName()) && Fc.isNotBlank(incoming.getChannelName())) {
            existing.setChannelName(incoming.getChannelName());
            patch.setChannelName(incoming.getChannelName());
            changed = true;
        }
        if (Fc.isBlank(existing.getChannelLine()) && Fc.isNotBlank(incoming.getChannelLine())) {
            existing.setChannelLine(incoming.getChannelLine());
            patch.setChannelLine(incoming.getChannelLine());
            changed = true;
        }
        if (Fc.isBlank(existing.getFileId()) && Fc.isNotBlank(incoming.getFileId())) {
            existing.setFileId(incoming.getFileId());
            patch.setFileId(incoming.getFileId());
            changed = true;
        }
        if (existing.getCallTime() == null) {
            existing.setCallTime(incoming.getCallTime());
            patch.setCallTime(incoming.getCallTime());
            changed = true;
        }
        return changed ? patch : null;
    }

    /** 端点名去掉 web 后缀就是坐席分机：3001web → 3001 */
    private String seatExtension(String endpointName) {
        if (Fc.isBlank(endpointName)) {
            return null;
        }
        String name = endpointName.trim();
        return name.toLowerCase().endsWith("web") ? name.substring(0, name.length() - 3) : name;
    }

    /** 呼出方式：网页端拨号记「网页拨号呼出」，其余（软电话、SIP 话机）记「分机直拨呼出」 */
    private CallOutTypeEnum outTypeOf(String endpointName) {
        if (Fc.isBlank(endpointName)) {
            return null;
        }
        return endpointName.trim().toLowerCase().endsWith("web")
                ? CallOutTypeEnum.OUT_WEB : CallOutTypeEnum.OUT;
    }

    /** 外呼结束：补接听时间、挂断状态与挂断时间。     * <p>接通与否按 Asterisk 的 {@code DIALSTATUS} 与 CDR 变量判定：DIALSTATUS=ANSWER
     * 才算接通，接听时间优先取 {@code CDR(answer)}，取不到再用 {@code CDR(start)+CDR(duration)-CDR(billsec)} 反推。</p>
     */
    public void finishOutbound(CallInfoDO call, AgiSupport support, EndpointsDO endpoint) {
        finishOutbound(call, support, endpoint, null);
    }

    /**
     * 外呼结束（带 AMD 结果）。
     *
     * <p>AMD 在接通后跑过 {@code AMD()} 才有值；识别出留言信箱/传真时挂断状态记
     * {@link CallHangStateEnum#MACHINE}——电话是接通了，但没跟真人说上话，
     * 统计和重呼都按未触达处理。</p>
     */
    public void finishOutbound(CallInfoDO call, AgiSupport support, EndpointsDO endpoint, String amdStatus) {
        if (call == null) {
            return;
        }
        try {
            String dialStatus = safeVariable(support, "DIALSTATUS");
            Date answerTime = resolveAnswerTime(support, dialStatus);
            // 接通瞬间的 AMD 结果已由 dialplan 宏经 AMI 先落库（D-T56-04）；本地兜底没取到时以库里的为准，
            // 否则收尾会把宏的结果覆盖成空，机器应答又变回「正常接通」
            String amd = AmdDetector.normalize(amdStatus);
            if (Fc.isBlank(amd) && call.getId() != null) {
                CallInfoDO latest = callInfoDao.getById(call.getId());
                amd = latest == null ? null : AmdDetector.normalize(latest.getAmdStatus());
            }
            call.setHangupTime(DateUtil.date())
                    .setState(CallStateEnum.HANG)
                    // 挂断方先到的更精确（对侧呼叫控制链路会写坐席分机或 user），本侧恒为 agent，只补空不覆盖
                    .setHangupUser(Fc.isBlank(call.getHangupUser()) ? HANGUP_BY_AGENT : call.getHangupUser());
            if (Fc.isNotBlank(amd)) {
                call.setAmdStatus(amd);
            }
            if (answerTime != null) {
                call.setAnswerTime(answerTime);
                call.setHangupState(AmdDetector.isMachine(amd)
                        ? CallHangStateEnum.MACHINE
                        : CallHangStateEnum.NORMALLY);
            } else {
                call.setHangupState(unansweredState(dialStatus, endpoint));
            }
            updateWithRetry(call);
            log.info("[Cdr] 外呼结束落库==>>uniqueid={}, dialStatus={}, answered={}",
                    call.getLinkedId(), dialStatus, answerTime != null);
            callEventPublisher.publish("call.hangup", call.getTenantCode(), call);
            callSummaryService.generateOnHangup(call.getId());
            autoCreateCustomer(call);
        } catch (Exception e) {
            log.error("[Cdr] 外呼结束记录更新失败(重试{}次)==>>linkedId={}, error={}",
                    CDR_WRITE_ATTEMPTS, call.getLinkedId(), e.toString(), e);
        }
    }

    /**
     * 外呼链路识别出机器应答（留言信箱/传真）：标记该通为 MACHINE。
     * <p>只改内存对象不立即落库——这通电话的收尾必经 {@link #finish}，
     * 由它 {@code updateById} 一次写下去；识别失败/空记录只告警。</p>
     */
    public void markMachine(CallInfoDO call, String amdStatus) {
        if (call == null) {
            return;
        }
        call.setAmdStatus(AmdDetector.normalize(amdStatus));
        call.setHangupState(CallHangStateEnum.MACHINE);
        log.warn("[Cdr] 外呼识别为机器应答，按未触达处理==>>linkedId={}, amd={}",
                call.getLinkedId(), call.getAmdStatus());
    }

    /**
     * 接通瞬间的 AMD 结果（dialplan 宏经 AMI UserEvent 回传，D-T56-04）立即落库。
     *
     * <p>不等 {@link #finishOutbound}：那要等到挂断，中间的查询都会看到「未检测」的中间态；
     * 识别为留言信箱/传真时同时置 MACHINE，统计与重呼按未触达处理。</p>
     */
    public void applyAmdResult(CallInfoDO call, String amdStatus) {
        if (call == null) {
            return;
        }
        String amd = AmdDetector.normalize(amdStatus);
        if (Fc.isBlank(amd)) {
            log.info("[Cdr] AMD 结果为空，忽略==>>linkedId={}", call.getLinkedId());
            return;
        }
        call.setAmdStatus(amd);
        if (AmdDetector.isMachine(amd)) {
            call.setHangupState(CallHangStateEnum.MACHINE);
        }
        updateWithRetry(call);
        log.info("[Cdr] AMD 结果回传落库==>>linkedId={}, amd={}", call.getLinkedId(), amd);
    }

    /** 新增记录：短重试后再判定失败 */
    private void saveWithRetry(CallInfoDO call) {
        int attempt = 0;
        while (true) {
            try {
                callInfoDao.save(call);
                return;
            } catch (RuntimeException e) {
                if (++attempt >= CDR_WRITE_ATTEMPTS) {
                    throw e;
                }
                ThreadUtil.sleep(CDR_WRITE_RETRY_INTERVAL_MS);
            }
        }
    }

    /** 按ID收尾：短重试后再判定失败 */
    private void updateWithRetry(CallInfoDO call) {
        int attempt = 0;
        while (true) {
            try {
                callInfoDao.updateById(call);
                return;
            } catch (RuntimeException e) {
                if (++attempt >= CDR_WRITE_ATTEMPTS) {
                    throw e;
                }
                ThreadUtil.sleep(CDR_WRITE_RETRY_INTERVAL_MS);
            }
        }
    }

    /**
     * 接通过的号码顺手建占位档案（{@code source=2}），坐席不必再切到档案页补录。
     * <p>只在"已接通 + 非内部通话"时做：未接通的骚扰/误拨和分机互拨不是客户。
     * 建档失败只告警，绝不影响通话记录本身。</p>
     */
    private void autoCreateCustomer(CallInfoDO call) {
        try {
            if (call == null || Fc.isBlank(call.getPhone())
                    || call.getType() == CallTypeEnum.INNER
                    || call.getAnswerTime() == null) {
                return;
            }
            // AGI 线程没有租户上下文，按这通电话的租户落档案
            TenantBroker.runAs(call.getTenantCode(),
                    tenant -> callCustomerService.autoCreateIfAbsent(call.getPhone()));
        } catch (Exception e) {
            log.warn("[Cdr] 自动建档失败，不影响通话记录==>>phone={}, error={}",
                    call == null ? null : PhoneMasker.mask(call.getPhone()), e.toString());
        }
    }

    /** 接通时间：优先 CDR(answer)，其次 start+duration-billsec 反推；DIALSTATUS 不是 ANSWER 一律当未接通 */
    private Date resolveAnswerTime(AgiSupport support, String dialStatus) {
        if (!"ANSWER".equalsIgnoreCase(dialStatus)) {
            return null;
        }
        try {
            String answer = safeVariable(support, "CDR(answer)");
            if (Fc.isNotBlank(answer)) {
                return DateUtil.parse(answer.trim());
            }
            int billsec = Fc.toInt(safeVariable(support, "CDR(billsec)"), 0);
            int duration = Fc.toInt(safeVariable(support, "CDR(duration)"), 0);
            String start = safeVariable(support, "CDR(start)");
            if (billsec > 0 && duration >= billsec && Fc.isNotBlank(start)) {
                return new Date(DateUtil.parse(start.trim()).getTime() + (long) (duration - billsec) * 1000L);
            }
        } catch (Exception e) {
            log.warn("[Cdr] 解析接听时间失败，按挂机时刻兜底==>>error={}", e.toString());
        }
        // 已接通但时间取不到：至少别把这条记成未接，否则呼损统计会虚高
        return DateUtil.date();
    }

    /** 未接通时的挂断原因：线路不存在优先，其次看 DIALSTATUS */
    private CallHangStateEnum unansweredState(String dialStatus, EndpointsDO endpoint) {
        if (endpoint == null) {
            return CallHangStateEnum.NOT_EXIST;
        }
        if (Fc.isBlank(dialStatus)) {
            return CallHangStateEnum.UN_ANSWER;
        }
        return switch (dialStatus.toUpperCase()) {
            case "BUSY" -> CallHangStateEnum.BUSY;
            case "NOANSWER" -> CallHangStateEnum.NO_ANSWER;
            case "CANCEL" -> CallHangStateEnum.REJECTED;
            case "CHANUNAVAIL", "CONGESTION" -> CallHangStateEnum.EMPTY;
            default -> CallHangStateEnum.UN_ANSWER;
        };
    }

    private String safeVariable(AgiSupport support, String name) {
        try {
            return support.getVariable(name);
        } catch (Exception e) {
            return null;
        }
    }

    private String safeUniqueId(AgiSupport support) {
        try {
            return support.getUniqueId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 录音标识：AgiHandler 在挂记录时就写进通道变量，这里原样带进 file_id 占位 */
    private String recordId(AgiSupport support) {
        try {
            return support.getVariable(VariableNameEnum.RECORD_ID.getName());
        } catch (Exception e) {
            log.warn("[Cdr] 读取录音标识失败==>>{}", e.toString());
            return null;
        }
    }

    /**
     * 中继线路标识（{@code trunk_<id>}，日终计费按它还原线路）。
     * <p>优先读 {@code CHANNEL_LINE}（人工/呼入链路由拨号计划写入）；机器人外呼走 Local 通道时
     * 该变量为空，回落调度器 Originate 带下来的 {@code lineId}——它是本次实际选中的线路。</p>
     * <p>两者都空时再回落通道名反解：呼入中继腿是 {@code PJSIP/trunk_<id>-<序号>}，
     * 但拨号计划从来不下发线路变量（2026-12-31 实测，见 docs/64 §九十五），
     * 会让呼入话单全部落进「(未走中继)」、日终计费与 CDR 统计的中继维度失真。
     * 只有解析结果确实是合法中继端点（{@link TrunkEndpoint#isValid}）才采用，
     * 坐席腿/本地腿拿到的分机号不写进来，保持原口径。</p>
     */
    private String channelLine(AgiSupport support) {
        String line = safeVariable(support, "CHANNEL_LINE");
        if (Fc.isBlank(line)) {
            line = safeVariable(support, VariableNameEnum.LINE_ID.getName());
        }
        line = Fc.isBlank(line) ? null : line.trim();
        if (line != null) {
            return line;
        }
        String endpoint = AsteriskChannelName.endpointOf(channelName(support));
        return TrunkEndpoint.isValid(endpoint) ? endpoint : null;
    }

    /**
     * 话单里的号码：外呼优先用被叫号码。
     * <p>
     * 机器人外呼走 {@code Local/dial-<callId>-...} 通道，AGI 跑在发起腿上，{@code getPhone()}
     * 拿到的是主叫（线路号码），直接落库会让后台通话记录显示"打给了自己的线路号"。
     * 调度器已经在 Originate 变量里带了被叫号码，这里优先用它。
     *
     * @param support AGI 通道
     * @return 被叫号码；外呼变量缺失时回落通道自身号码
     */
    private String resolveDialedPhone(AgiSupport support) {
        String dialed = safeVariable(support, VariableNameEnum.DIAL_PHONE.getName());
        return Fc.isBlank(dialed) ? support.getPhone() : dialed.trim();
    }

    /**
     * 话单里的「号码」是这通电话的对方：呼入记主叫、外呼记被叫。
     * 以前统一取 dnid，呼入会把自家热线 DID 写进来，后台通话记录看不出是谁打进来的。
     */
    private String resolveContactPhone(AgiSupport support, int callType) {
        if (callType == CallTypeEnum.IN.getValue()) {
            String caller = callerIdNumber(support);
            if (Fc.isNotBlank(caller)) {
                return caller;
            }
        }
        return resolveDialedPhone(support);
    }

    /**
     * 呼入的被叫号码（DID），落到 {@code call_info.context}：
     * 号码位已被主叫占用，这里保留打进的是哪条热线，方便按 DID 统计与排查。
     */
    private String resolveCalledDid(AgiSupport support, int callType) {
        if (callType != CallTypeEnum.IN.getValue()) {
            return null;
        }
        String called = safeVariable(support, "EXTEN");
        if (Fc.isBlank(called) && support.request() != null) {
            called = support.request().getDnid();
        }
        if (Fc.isBlank(called)) {
            return null;
        }
        String cleaned = called.replaceAll("[^0-9*#+]", "");
        return Fc.isBlank(cleaned) ? null : cleaned;
    }

    /** FastAGI 的 callerid number，可能带引号和显示名，只留可拨字符 */
    private String callerIdNumber(AgiSupport support) {
        try {
            String caller = support.request() == null ? null : support.request().getCallerIdNumber();
            if (Fc.isBlank(caller)) {
                return null;
            }
            String cleaned = caller.replaceAll("[^0-9*#+]", "");
            return Fc.isBlank(cleaned) ? null : cleaned;
        } catch (Exception e) {
            return null;
        }
    }

    private String channelName(AgiSupport support) {
        try {
            return AsteriskChannelName.limit(support.channel() == null ? null : support.channel().getName(), 255);
        } catch (Exception e) {
            return null;
        }
    }

    private String uniqueIdQuietly(AgiSupport support) {
        try {
            return support.getUniqueId();
        } catch (Exception e) {
            return null;
        }
    }
}
