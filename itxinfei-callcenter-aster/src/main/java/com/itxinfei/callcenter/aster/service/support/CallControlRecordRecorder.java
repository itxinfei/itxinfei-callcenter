package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.core.date.DateUtil;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.service.impl.CallControlServiceImpl;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * 点击外呼链路的通话记录落库：把呼叫控制会话（点击外呼/咨询转/三方会议）补写进 call_info，
 * 让坐席在工作台打的电话也能出现在通话记录页、被质检与报表统计。
 *
 * <p>为什么单独一个组件：{@link CallRecordRecorder} 只服务 AGI/IVR 链路（拨号器、呼入、机器人），
 * 那条链路有 Asterisk 通道变量（DIALSTATUS/CDR 等）可依赖；点击外呼走 AMI Originate + dialplan
 * from-internal，没有任何 AGI 变量，只能按会话状态机落库。两条链路写同一张表、同一套字段口径，
 * 本组件只补状态机差异。</p>
 *
 * <p>挂载方式：由 {@code CallControlServiceImpl#emit} 统一回调 {@link #onEvent}——emit 是会话状态迁移的
 * 唯一出口，不会漏事件；同一次状态迁移可能并发多次回调，落库用 began/finished 两个集合做幂等。
 * 任何异常都只告警，绝不影响通话本身。</p>
 *
 * <p>字段口径：type=OUT、outType=OUT_WEB(22 网页拨号)；state 按 RING→ANSWER→HANG 推进；
 * linkedId/channelName 在应答/收尾时回填（Originate 响应可能迟到）；首插时机受 uniqueid 约束——
 * 拿不到 uniqueid 时不先落库，等首个带它的事件再落，避免本链路与 AGI 链路各写一条（O-T56-01）；
 * 录音标识 file_id 先写 Asterisk
 * 回传用的 recordId（网页外呼=24 位 hex，会议=conf_<room>），回传成功后由 saveFile 换成真实文件 ID。
 * 挂断状态拿不到 Asterisk cause 明细（emit 不带），按「是否接通过」判定：接通过=正常挂断，未接通=未接听，
 * 与 {@code CallRecordRecorder.unansweredState} 的兜底口径一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallControlRecordRecorder {

    private final CallInfoDao callInfoDao;
    private final CallEventPublisher callEventPublisher;
    /** 落库专用单线程池：保序消费，避免同步写库拖住 AMI 事件派发线程 */
    @Qualifier("cdrExecutor")
    private final Executor cdrExecutor;

    /**
     * callId -> 已落库的占位记录。computeIfAbsent 保证同一通通话只 insert 一次；
     * 会话被 cleanupSessions 回收时由 forget 清除，避免长期运行内存膨胀。
     */
    private final Map<String, CallInfoDO> began = new ConcurrentHashMap<>();

    /** callId 收尾标记：终态事件可能重复到达（Local 双腿、迟到 FAILED），只更新一次 */
    private final Set<String> finished = ConcurrentHashMap.newKeySet();

    /** begin 次数计数，每 PURGE_THRESHOLD 次触发一次内存裁剪 */
    private long beginCount;
    private static final int PURGE_THRESHOLD = 500;

    /**
     * 会话事件回调。状态语义取自 {@link CallControlServiceImpl} 的状态常量，避免第二套口径。
     */
    public void onEvent(CallControlCallVO call) {
        if (call == null || Fc.isBlank(call.getCallId())) {
            return;
        }
        // 会话对象会被后续事件继续改写，先拍快照再入队，否则消费者读到的是“未来”状态
        final CallControlCallVO snapshot;
        synchronized (call) {
            snapshot = copyOf(call);
        }
        // 异步落库：emit 跑在 AMI 单线程事件派发上，同步写库会阻塞后续所有通道事件
        cdrExecutor.execute(() -> handle(snapshot));
    }

    private void handle(CallControlCallVO call) {
        try {
            String status = call.getStatus();
            if (CallControlServiceImpl.STATUS_ORIGINATING.equals(status)
                    || CallControlServiceImpl.STATUS_RINGING.equals(status)) {
                begin(call);
            } else if (CallControlServiceImpl.STATUS_ANSWERED.equals(status)) {
                answer(call);
            } else if (CallControlServiceImpl.STATUS_HUNGUP.equals(status)
                    || CallControlServiceImpl.STATUS_FAILED.equals(status)
                    || CallControlServiceImpl.STATUS_TRANSFERRED.equals(status)) {
                finish(call);
            }
        } catch (Exception exception) {
            log.warn("[Cdr][CallControl] 通话记录处理失败，不影响呼叫==>>call={}, status={}, error={}",
                    call.getCallId(), call.getStatus(), exception.getMessage());
        }
    }

    /**
     * 落库快照：只复制落库相关字段；spyChannel/transferredChannel/thirdAnswerNotified 是通道回收用的内部标记，与落库无关。
     */
    private CallControlCallVO copyOf(CallControlCallVO source) {
        CallControlCallVO target = new CallControlCallVO();
        target.setCallId(source.getCallId());
        target.setSeatId(source.getSeatId());
        target.setSeatNo(source.getSeatNo());
        target.setSeatName(source.getSeatName());
        target.setExtension(source.getExtension());
        target.setAgentEndpoint(source.getAgentEndpoint());
        target.setDevice(source.getDevice());
        target.setAgentChannel(source.getAgentChannel());
        target.setTarget(source.getTarget());
        target.setTargetChannel(source.getTargetChannel());
        target.setLinkedId(source.getLinkedId());
        target.setStatus(source.getStatus());
        target.setDetail(source.getDetail());
        target.setHeld(source.getHeld());
        target.setHeldAt(source.getHeldAt());
        target.setMonitorMode(source.getMonitorMode());
        target.setThirdTarget(source.getThirdTarget());
        target.setThirdChannel(source.getThirdChannel());
        target.setRoom(source.getRoom());
        target.setThirdJoined(source.getThirdJoined());
        target.setConsultDetail(source.getConsultDetail());
        target.setCreatedAt(source.getCreatedAt());
        target.setAnsweredAt(source.getAnsweredAt());
        target.setEndedAt(source.getEndedAt());
        target.setTenantCode(source.getTenantCode());
        target.setClosedBy(source.getClosedBy());
        target.setFileId(source.getFileId());
        target.setHangupCauseText(source.getHangupCauseText());
        return target;
    }

    /** 会话被回收时同步清理落库状态 */
    public void forget(String callId) {
        if (callId == null) {
            return;
        }
        began.remove(callId);
        finished.remove(callId);
    }

    /**
     * 写入录音标识占位（咨询转/三方会议）：会议的 ConfBridge 录音比主叫腿 MixMonitor 段更完整，
     * 直接覆盖 insert 时写的 recordId。录音回传后由 {@code CallInfoServiceImpl#saveFile} 换成真实文件 ID。
     * 会话还没落库时静默跳过（不会发生：consult/conference 之前必有 ORIGINATING/RINGING 事件）；异常只告警。
     */
    public void bindFileId(String callId, String fileId, String tenantCode) {
        if (Fc.isBlank(callId) || Fc.isBlank(fileId)) {
            return;
        }
        CallInfoDO record = began.get(callId);
        if (record == null) {
            log.warn("[Cdr][CallControl] 录音标识无处可写，会话未落库==>>call={}, fileId={}", callId, fileId);
            return;
        }
        synchronized (record) {
            if (fileId.equals(record.getFileId())) {
                return;
            }
            runInTenant(tenantCode, () -> {
                CallInfoDO update = new CallInfoDO().setId(record.getId()).setFileId(fileId);
                callInfoDao.updateById(update);
                record.setFileId(fileId);
            });
        }
        log.info("[Cdr][CallControl] 录音标识占位==>>uniqueid={}, fileId={}", record.getLinkedId(), fileId);
    }

    /**
     * API 主动挂断后再收到 Asterisk Hangup 事件时，补写挂断原因。
     * 主动挂断路径（{@code CallControlServiceImpl#hangup}）没有 Asterisk cause，
     * 迟到的 HangupEvent 是这条信息的唯一来源；记录已收尾，只允许补字段，不改状态。
     * 挂断方不在这里改：两条腿的 Hangup 事件到达顺序不稳定，用事件 channel 重判会把
     * 主动路径定好的「坐席挂断」误改成「用户挂断」。挂断方以首次收尾为准。
     * 记录已被 purge 时静默跳过（极端晚到，不影响通话本身）。
     */
    public void refreshClosingInfo(CallControlCallVO call) {
        if (call == null || Fc.isBlank(call.getCallId())) {
            return;
        }
        try {
            String cause = call.getHangupCauseText();
            if (Fc.isBlank(cause)) {
                return;
            }
            CallInfoDO record = began.get(call.getCallId());
            if (record == null || Fc.isNotBlank(record.getHangupCause())) {
                return;
            }
            runInTenant(call.getTenantCode(), () -> {
                record.setHangupCause(cause);
                updateWithoutFileId(record, () -> callInfoDao.updateById(record));
                log.info("[Cdr][CallControl] 补齐挂断信息==>>uniqueid={}, cause={}",
                        record.getLinkedId(), record.getHangupCause());
            });
        } catch (Exception exception) {
            log.warn("[Cdr][CallControl] 补齐挂断信息失败，不影响呼叫==>>call={}, error={}",
                    call.getCallId(), exception.getMessage());
        }
    }

    private void begin(CallControlCallVO call) {
        // 无主会话（按 channel 挂断孤儿通道、服务重启后的残留 callId）不落库，避免污染记录列表
        if (call.getSeatId() == null || Fc.isBlank(call.getTarget())) {
            return;
        }
        // 裁剪计数不能只挂在「真的落了库」的分支上：否则大量无 uniqueid 的首插被延后时
        // began/finished 只增不减，长期运行内存膨胀。
        if (++beginCount % PURGE_THRESHOLD == 0) {
            began.keySet().removeIf(finished::contains);
            finished.removeIf(id -> !began.containsKey(id));
        }
        // O-T56-01 残余并发窗口的闭合手段（docs/64 §99.4 三选一之③）：
        // 本链路首插多发生在 ORIGINATING/RINGING，此刻 AMI 事件往往还没带上 uniqueid。
        // 若照直先落一条 linked_id 为空的记录，后到的外呼 AGI 链路按 linked_id 查不到它，
        // 仍会另写一条，两条永久并存（dev 实测 13 条 out_type=22 记录 linked_id 为空）。
        // 因此 uniqueid 未就绪时先不落库，等首个带 uniqueid 的事件（应答/收尾）再落，
        // 那时两条链路按 linked_id 自然对上，复用与补字段逻辑生效；
        // 整通都拿不到 uniqueid 的极端情况由 answer/finish 的 computeIfAbsent 兜底，不会丢单。
        if (Fc.isBlank(call.getLinkedId())) {
            log.info("[Cdr][CallControl] uniqueid 未就绪，首插延后至带 uniqueid 的事件==>>call={}, seat={}, target={}",
                    call.getCallId(), call.getSeatNo(), PhoneMasker.mask(call.getTarget()));
            return;
        }
        began.computeIfAbsent(call.getCallId(), id -> inTenant(call.getTenantCode(), () -> insertOrReuse(call)));
    }

    /**
     * 落库前先按 linked_id 去重。
     * <p>同一通点击外呼会被两条链路各写一次：本组件走 AMI Originate 事件（out_type=22），坐席腿经 dialplan
     * outbound-dialer → callout.agi 又落一条（{@code CallRecordRecorder#beginOutbound}，out_type=21），
     * 各写各的就出现「一通电话两条话单」（O-T56-01）。命中既有记录就复用并补齐空字段，不再新增；
     * 对侧 {@code findByLinkedId}/{@code mergeInto} 是同一套口径。</p>
     */
    private CallInfoDO insertOrReuse(CallControlCallVO call) {
        CallInfoDO incoming = build(call);
        CallInfoDO existing = findByLinkedId(incoming.getLinkedId());
        if (existing != null) {
            CallInfoDO patch = mergeInto(existing, incoming);
            if (patch != null) {
                // patch 只含 id + 非空列，仅写补进去的字段，不覆盖另一条链路刚写的收尾值
                callInfoDao.updateById(patch);
            }
            log.info("[Cdr][CallControl] 话单已由外呼 AGI 链路落库，复用不新增==>>uniqueid={}, id={}",
                    existing.getLinkedId(), existing.getId());
            return existing;
        }
        callInfoDao.save(incoming);
        log.info("[Cdr][CallControl] 网页外呼开始落库==>>uniqueid={}, phone={}, seat={}, ext={}",
                incoming.getLinkedId(), PhoneMasker.mask(incoming.getPhone()), call.getSeatNo(), incoming.getExtension());
        callEventPublisher.publish("call.begin", call.getTenantCode(), incoming);
        return incoming;
    }

    /** 查重失败只告警、按新记录写：去重是防重复，不能让它把通话带崩 */
    private CallInfoDO findByLinkedId(String linkedId) {
        if (Fc.isBlank(linkedId)) {
            return null;
        }
        try {
            return callInfoDao.getByLinkedId(linkedId);
        } catch (Exception exception) {
            log.warn("[Cdr][CallControl] 按 uniqueid 查询既有话单失败，本次按新记录写==>>uniqueid={}, error={}",
                    linkedId, exception.toString());
            return null;
        }
    }

    /** 既有话单补齐空字段，返回需要落库的增量；没补任何字段返回 null。先到者为准，不覆盖已写值 */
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

    private CallInfoDO build(CallControlCallVO call) {
        Date now = DateUtil.date();
        return new CallInfoDO()
                .setType(CallTypeEnum.OUT)
                .setOutType(CallOutTypeEnum.OUT_WEB)
                .setPhone(cleanPhone(call.getTarget()))
                .setExtension(call.getExtension())
                .setLinkedId(call.getLinkedId())
                .setChannelName(call.getAgentChannel())
                .setState(CallStateEnum.RING)
                .setIsTransfer(Boolean.FALSE)
                .setCallTime(toDate(call.getCreatedAt(), now))
                // 录音标识占位：dialplan 以此命名/回传录音，回传成功后 saveFile 换成真实文件 ID
                .setFileId(Fc.isBlank(call.getFileId()) ? null : call.getFileId());
    }

    private void answer(CallControlCallVO call) {
        if (finished.contains(call.getCallId())) {
            // 盲转把原被叫腿重定向后会重新拨号，迟到的 ANSWERED 不能再把已收尾的记录改回接听态
            return;
        }
        CallInfoDO record = began.computeIfAbsent(call.getCallId(),
                id -> inTenant(call.getTenantCode(), () -> insertOrReuse(call)));
        if (record == null) {
            return;
        }
        runInTenant(call.getTenantCode(), () -> {
            record.setState(CallStateEnum.ANSWER)
                    .setAnswerTime(toDate(call.getAnsweredAt(), DateUtil.date()));
            fillLinked(record, call);
            updateWithoutFileId(record, () -> callInfoDao.updateById(record));
        });
    }

    private void finish(CallControlCallVO call) {
        if (!finished.add(call.getCallId())) {
            return;
        }
        CallInfoDO record = began.computeIfAbsent(call.getCallId(),
                id -> inTenant(call.getTenantCode(), () -> insertOrReuse(call)));
        if (record == null) {
            return;
        }
        boolean transferred = CallControlServiceImpl.STATUS_TRANSFERRED.equals(call.getStatus());
        runInTenant(call.getTenantCode(), () -> {
            record.setState(CallStateEnum.HANG)
                    .setHangupTime(toDate(call.getEndedAt(), DateUtil.date()))
                    .setHangupUser(resolveHangupUser(call))
                    .setHangupCause(call.getHangupCauseText())
                    // 机器应答（MACHINE）是对侧 AGI 链路的精确结论，比「接通过没有」的粗口径优先，不能覆盖
                    .setHangupState(record.getHangupState() == CallHangStateEnum.MACHINE
                            ? CallHangStateEnum.MACHINE
                            : record.getAnswerTime() != null
                                    ? CallHangStateEnum.NORMALLY
                                    : CallHangStateEnum.UN_ANSWER)
                    .setIsTransfer(transferred);
            fillLinked(record, call);
            updateWithoutFileId(record, () -> callInfoDao.updateById(record));
        });
        log.info("[Cdr][CallControl] 网页外呼结束落库==>>uniqueid={}, answered={}, hangupUser={}, transfer={}",
                record.getLinkedId(), record.getAnswerTime() != null, record.getHangupUser(), transferred);
        callEventPublisher.publish("call.hangup", call.getTenantCode(), record);
    }

    /**
     * Originate 响应与通道名可能晚于首条事件到达，后到时补进记录；
     * updateById 忽略 null 列，这里只在原值为空时回填，不覆盖已有值。
     */
    private void fillLinked(CallInfoDO record, CallControlCallVO call) {
        if (Fc.isBlank(record.getLinkedId()) && Fc.isNotBlank(call.getLinkedId())) {
            record.setLinkedId(call.getLinkedId());
        }
        if (Fc.isBlank(record.getChannelName()) && Fc.isNotBlank(call.getAgentChannel())) {
            record.setChannelName(call.getAgentChannel());
        }
    }

    /**
     * 挂断方口径与 call_info 历史数据一致：坐席挂断存分机号，客户/第三方挂断存 user。
     */
    private String resolveHangupUser(CallControlCallVO call) {
        if ("agent".equals(call.getClosedBy())) {
            return Fc.isBlank(call.getExtension()) ? "agent" : call.getExtension();
        }
        return "user".equals(call.getClosedBy()) ? "user" : null;
    }

    /** 号码只留可拨字符，与 CallRecordRecorder 清洗口径一致 */
    private String cleanPhone(String phone) {
        if (Fc.isBlank(phone)) {
            return null;
        }
        String cleaned = phone.replaceAll("[^0-9*#+]", "");
        return Fc.isBlank(cleaned) ? null : cleaned;
    }

    private Date toDate(LocalDateTime time, Date fallback) {
        if (time == null) {
            return fallback;
        }
        return Date.from(time.atZone(ZoneId.of("Asia/Shanghai")).toInstant());
    }

    /**
     * 常规状态更新不碰 file_id：录音 ID 归 insert（首写占位）、bindFileId（转会议改占位）、
     * saveFile（回传后换真实文件 ID）三条路径管理。录音上传与 AMI 事件到达顺序不稳定，
     * 若这里全量 updateById，迟到的状态更新会把内存里的旧占位/真值写回，覆盖回传结果。
     */
    private void updateWithoutFileId(CallInfoDO record, Runnable update) {
        String fileId = record.getFileId();
        record.setFileId(null);
        try {
            update.run();
        } finally {
            record.setFileId(fileId);
        }
    }

    /** 落库必须带租户上下文（表级租户隔离依赖 TenantContextHolder），AMI 线程与部分 HTTP 路径没有现成上下文 */
    private <T> T inTenant(String tenantCode, java.util.function.Supplier<T> action) {
        if (Fc.isBlank(tenantCode)) {
            return action.get();
        }
        return TenantBroker.applyAs(tenantCode, tenant -> action.get());
    }

    /** 无返回值的落库动作同样要走租户上下文 */
    private void runInTenant(String tenantCode, Runnable action) {
        if (Fc.isBlank(tenantCode)) {
            action.run();
            return;
        }
        TenantBroker.runAs(tenantCode, tenant -> action.run());
    }
}
