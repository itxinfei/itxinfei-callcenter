package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.FullBusyTypeEnum;
import com.itxinfei.callcenter.aster.constants.OverflowTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueuesDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.handler.nodes.granter.TransferGranter;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.function.Supplier;

/**
 * 呼入号码路由分派。
 * <p>
 * Gate 1 落坐席、技能组、SIP、IVR 四类目标。IVR 目标把 {@code call_route.route_value}
 * 解析成 {@code ivr_call_route.id} 后交回 AgiHandler 执行流程；放音目标仍需要本地媒体路径，
 * 这里明确返回未就绪原因，不播放默认音、也不假装成功。
 *
 * @author itxinfei
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InboundRouteDispatcher {

    private static final int DEFAULT_RING_SECONDS = 30;

    /** 溢出链最大跳数：A 溢出到 B、B 又溢出回 A 这类互溢会死循环，超过即停止并交回上层挂断 */
    private static final int MAX_OVERFLOW_DEPTH = 3;

    /**
     * 未接通状态集合：队列满、无坐席、排队超时、坐席全部掉线，都算"这通没接上"。
     * 判断用 QUEUESTATUS 而不是只看 ABANDONED，因为超时场景下 ABANDONED 有时不写入。
     */
    private static final java.util.Set<String> MISSED_QUEUE_STATUS = java.util.Set.of(
            "TIMEOUT", "FULL", "JOINEMPTY", "LEAVEEMPTY", "JOINUNAVAIL", "LEAVEUNAVAIL");

    /**
     * 路由目标查找结果：{@code value} 是当前租户可见的目标；{@code crossTenant} 为目标确实存在但属于其他租户。
     * 两者都为空/假才是「目标不存在」。
     */
    private record TargetLookup<T>(T value, boolean crossTenant) {
    }

    private final CallSeatDao callSeatDao;
    private final CallSkillGroupDao callSkillGroupDao;
    private final QueuesDao queuesDao;
    private final CallRouteDao ivrRouteDao;
    private final PhysicalNameResolver physicalNameResolver;
    private final ServiceEvalService serviceEvalService;
    private final VoicePathResolver voicePathResolver;

    /**
     * @param handled 分派动作是否真正执行；未执行时由调用方挂断
     * @param action  dial / queue / none
     * @param target  分机、队列名或 SIP 地址
     * @param reason  稳定原因码，写入日志和通道变量
     */
    public record DispatchResult(boolean handled, String action, String target, String reason) {

        public static DispatchResult ok(String action, String target, String reason) {
            return new DispatchResult(true, action, target, reason);
        }

        public static DispatchResult fail(String action, String target, String reason) {
            return new DispatchResult(false, action, target, reason);
        }
    }

    public DispatchResult dispatch(AgiSupport support, CallRouteDO route) {
        if (route == null) {
            return DispatchResult.fail("none", null, "NO_ROUTE");
        }
        CallRouteTargetEnum target = route.getRouteType();
        if (target == null) {
            return DispatchResult.fail("none", null, "NO_TARGET_TYPE");
        }
        return switch (target) {
            case SEAT -> dialSeat(support, route);
            case SKILL_GROUP -> queue(support, route);
            case SIP -> dialSip(support, route);
            case VOICE -> DispatchResult.fail("none", route.getRouteValue(), "VOICE_NOT_READY");
            case IVR -> resolveIvr(route);
            case OUTBOUND -> DispatchResult.fail("none", route.getRouteValue(), "OUTBOUND_TARGET_ON_INBOUND");
        };
    }

    private DispatchResult resolveIvr(CallRouteDO route) {
        return resolveIvrTarget(route.getRouteValue());
    }

    /**
     * 把 IVR 目标值解析成 ivr_call_route.id。支持直接填数字 ID 或填 route_code。
     * 号码路由的 route_value 和技能组的 overflow_value 共用这一套解析，避免两处口径不一。
     * 只做解析和状态校验，真正执行流程由 AgiHandler 完成。
     */
    private DispatchResult resolveIvrTarget(String value) {
        if (Fc.isBlank(value)) {
            return DispatchResult.fail("ivr", null, "IVR_TARGET_INVALID");
        }
        Long ivrId = parseId(value);
        Supplier<com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO> query = ivrId != null
                ? () -> ivrRouteDao.getById(ivrId)
                : () -> ivrRouteDao.getOne(Wrappers.getQueryWrapper()
                        .eq(com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO::getRouteCode, value.trim()));
        TargetLookup<com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO> lookup = lookupRouteTarget(
                "IVR路由", ivrId != null ? ivrId : value, query,
                () -> TenantBroker.noneAs(query::get));
        if (lookup.crossTenant()) {
            return DispatchResult.fail("ivr", value, "IVR_ROUTE_CROSS_TENANT");
        }
        com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO ivrRoute = lookup.value();
        if (ivrRoute == null) {
            return DispatchResult.fail("ivr", value, "IVR_ROUTE_NOT_FOUND");
        }
        if (!Boolean.TRUE.equals(ivrRoute.getStatus())) {
            return DispatchResult.fail("ivr", String.valueOf(ivrRoute.getId()), "IVR_ROUTE_DISABLED");
        }
        if (!Integer.valueOf(1).equals(ivrRoute.getProcess())) {
            return DispatchResult.fail("ivr", String.valueOf(ivrRoute.getId()), "IVR_ROUTE_NOT_INBOUND");
        }
        return DispatchResult.ok("ivr", String.valueOf(ivrRoute.getId()), "IVR_READY");
    }

    /**
     * 按当前租户读取路由目标（坐席/技能组/IVR 路由）。目标查不到时再跳过租户过滤确认一次：
     * 确实存在说明是跨租户引用，明确拒绝并告警，不再静默挂断让配置错误无从排查。
     *
     * @param anyTenant 跳过租户过滤的同一查询，仅在校验阶段执行
     */
    private <T extends TenantEntity> TargetLookup<T> lookupRouteTarget(String label, Object id,
                                                                       Supplier<T> scoped,
                                                                       Supplier<T> anyTenant) {
        T own = scoped.get();
        if (own != null) {
            return new TargetLookup<>(own, false);
        }
        T other = anyTenant.get();
        if (other != null) {
            log.warn("呼入路由目标跨租户，已拒绝：{} id={}, 目标租户={}, 当前租户={}",
                    label, id, other.getTenantCode(), TenantContextHolder.getTenantCode());
            return new TargetLookup<>(null, true);
        }
        return new TargetLookup<>(null, false);
    }

    private DispatchResult dialSeat(AgiSupport support, CallRouteDO route) {
        Long seatId = parseId(route.getRouteValue());
        if (seatId == null) {
            return DispatchResult.fail("dial", route.getRouteValue(), "SEAT_TARGET_INVALID");
        }
        TargetLookup<CallSeatDO> lookup = lookupRouteTarget("坐席", seatId,
                () -> callSeatDao.getById(seatId),
                () -> TenantBroker.noneAs(() -> callSeatDao.getById(seatId)));
        if (lookup.crossTenant()) {
            return DispatchResult.fail("dial", route.getRouteValue(), "SEAT_CROSS_TENANT");
        }
        CallSeatDO seat = lookup.value();
        if (seat == null) {
            return DispatchResult.fail("dial", route.getRouteValue(), "SEAT_NOT_FOUND");
        }
        if (Boolean.FALSE.equals(seat.getEnabled())) {
            return DispatchResult.fail("dial", seat.getExtension(), "SEAT_DISABLED");
        }
        if (Fc.isBlank(seat.getExtension())) {
            return DispatchResult.fail("dial", null, "SEAT_NO_EXTENSION");
        }

        String endpointId = Fc.isBlank(seat.getEndpointId())
                ? physicalNameResolver.endpointId(seat.getExtension(), seat.getTenantCode())
                : seat.getEndpointId();

        String dialString = "PJSIP/" + endpointId + "," + DEFAULT_RING_SECONDS + ",t";
        int result = support.exec("dial", dialString);
        String dialStatusValue = support.getVariable("DIALSTATUS");
        String dialStatus = Fc.isBlank(dialStatusValue)
                ? "UNKNOWN" : dialStatusValue.trim().toUpperCase();
        log.info("呼入分派坐席：seatId={}, extension={}, endpoint={}, dialStatus={}, exec={}",
                seatId, seat.getExtension(), endpointId, dialStatus, result);
        // DIALSTATUS 才是这通电话的真实结果：主叫在 Dial 阻塞期间挂断，exec 会返回 -1，
        // 但坐席那时可能已经接了并通话过若干秒，只看 exec 会把接通过的电话记成失败、话单也丢了坐席分机
        if ("ANSWER".equals(dialStatus)) {
            // 坐席接了电话，Dial 返回时客户通道已经回到 AGI 手里，正是播评价的时点
            TransferGranter.rememberAgent(support.channel(), seat.getExtension());
            serviceEvalService.evaluate(support, endpointId);
            return DispatchResult.ok("dial", endpointId, "DIAL_ANSWER");
        }
        if (result < 0) {
            return DispatchResult.fail("dial", endpointId, "DIAL_ERROR");
        }
        return DispatchResult.fail("dial", endpointId, "DIAL_" + dialStatus);
    }

    private DispatchResult queue(AgiSupport support, CallRouteDO route) {
        Long groupId = parseId(route.getRouteValue());
        if (groupId == null) {
            return DispatchResult.fail("queue", route.getRouteValue(), "QUEUE_TARGET_INVALID");
        }
        TargetLookup<CallSkillGroupDO> lookup = lookupRouteTarget("技能组", groupId,
                () -> callSkillGroupDao.getById(groupId),
                () -> TenantBroker.noneAs(() -> callSkillGroupDao.getById(groupId)));
        if (lookup.crossTenant()) {
            return DispatchResult.fail("queue", route.getRouteValue(), "QUEUE_GROUP_CROSS_TENANT");
        }
        CallSkillGroupDO group = lookup.value();
        if (group == null) {
            return DispatchResult.fail("queue", route.getRouteValue(), "QUEUE_GROUP_NOT_FOUND");
        }
        return enqueue(support, group, 0);
    }

    /**
     * 把客户送进技能组队列：首次分派（depth=0）与溢出跳转（depth>0）共用同一条路径。
     * <p>depth 是已发生的溢出次数，超过 {@link #MAX_OVERFLOW_DEPTH} 不再继续跳转，防止两个组互相溢出成环。</p>
     */
    private DispatchResult enqueue(AgiSupport support, CallSkillGroupDO group, int depth) {
        if (Boolean.FALSE.equals(group.getEnabled())) {
            return DispatchResult.fail("queue", group.getQueueName(), "QUEUE_GROUP_DISABLED");
        }
        if (Fc.isBlank(group.getQueueName())) {
            return DispatchResult.fail("queue", null, "QUEUE_NAME_EMPTY");
        }
        String queueName = physicalNameResolver.queueName(group.getQueueName().trim(), group.getTenantCode());
        if (queuesDao.getById(queueName) == null) {
            return DispatchResult.fail("queue", queueName, "QUEUE_NOT_PROVISIONED");
        }

        // 转坐席提示音：进队列前播给客户听（"正在为您转接"这类），没配就不播，别硬塞默认音
        if (!Fc.isNull(group.getAgentVoice())) {
            try {
                support.playback(voicePathResolver.resolve(String.valueOf(group.getAgentVoice())));
            } catch (Exception e) {
                log.warn("转坐席提示音播放失败，直接进队列：queue={}, error={}", queueName, e.getMessage());
            }
        }

        // group.timeOut 是 queues.timeout（单个成员振铃秒数），不是 Queue() 的 caller 等待时长。
        // 这里把 Queue() 的 timeout 留空，排队等待使用 Asterisk 默认/队列配置，避免把 45 秒振铃误当 45 毫秒等待。
        int result = support.exec("queue", queueName, "cn");
        String queueStatusValue = support.getVariable("QUEUESTATUS");
        String abandoned = support.getVariable("ABANDONED");
        // Queue 应用返回负值不是"执行出错"，是"客户没被任何坐席接起"（排队超时/全忙/放弃）的正常结局；
        // 通道还活着说明客户还在线，必须继续走未接通处理（含溢出），不能当执行失败直接返回。
        // 超时时 Asterisk 有的版本不写 QUEUESTATUS（实测只写 ABANDONED），这里按 TIMEOUT 兜底。
        boolean channelAlive = !support.isHangup();
        if (result < 0 && !channelAlive) {
            log.info("呼入分派队列：groupId={}, queue={}, 客户已挂断, exec={}, depth={}",
                    group.getId(), queueName, result, depth);
            return DispatchResult.ok("queue", queueName, "QUEUE_CALLER_HANGUP");
        }
        String queueStatus = Fc.isBlank(queueStatusValue)
                ? (result < 0 ? "TIMEOUT" : "UNKNOWN") : queueStatusValue.trim().toUpperCase();
        log.info("呼入分派队列：groupId={}, queue={}, status={}, abandoned={}, exec={}, depth={}",
                group.getId(), queueName, queueStatus, abandoned, result, depth);

        if (result < 0 && !MISSED_QUEUE_STATUS.contains(queueStatus) && !"TRUE".equalsIgnoreCase(abandoned)) {
            // 通道活着却没拿到任何状态：无从判断结局，按执行失败上报，避免把真实异常吞掉
            return DispatchResult.fail("queue", queueName, "QUEUE_ERROR");
        }
        boolean missed = result < 0 || "TRUE".equalsIgnoreCase(abandoned) || MISSED_QUEUE_STATUS.contains(queueStatus);
        if (missed) {
            return handleMissed(support, group, queueName, queueStatus, abandoned, depth);
        }
        // 走到这里说明客户被坐席接过（没放弃、没全忙、没空队列），队列返回后客户通道仍活着
        TransferGranter.rememberAgent(support.channel(), support.getVariable("MEMBERINTERFACE"));
        serviceEvalService.evaluate(support, queueName);
        return DispatchResult.ok("queue", queueName, "QUEUE_" + queueStatus);
    }

    /**
     * 队列没接上时的处理。技能组上的"全忙处理"决定走向：
     * <ul>
     *   <li>{@code QUEUE}(0，存量默认)：不做额外动作，交回上层按老行为挂机——存量 10 条技能组全配的 0，不能因为加功能改掉它们的表现；</li>
     *   <li>{@code OVERFLOW}(1)：按 {@code overflow_type} 转 IVR / 转技能组 / 转外线 / 挂机；</li>
     *   <li>{@code HANGUP}(2)：直接挂机。</li>
     * </ul>
     * 客户自己挂断时通道已失，任何溢出都无从谈起，先判存活再谈策略。
     */
    private DispatchResult handleMissed(AgiSupport support, CallSkillGroupDO group,
                                        String queueName, String queueStatus, String abandoned, int depth) {
        if (support.isHangup()) {
            return DispatchResult.ok("queue", queueName, "QUEUE_CALLER_HANGUP");
        }
        String reason = MISSED_QUEUE_STATUS.contains(queueStatus)
                ? "QUEUE_" + queueStatus
                : ("TRUE".equalsIgnoreCase(abandoned) ? "QUEUE_ABANDONED" : "QUEUE_" + queueStatus);
        FullBusyTypeEnum fullBusy = group.getFullBusyType() == null
                ? FullBusyTypeEnum.QUEUE : group.getFullBusyType();
        if (fullBusy != FullBusyTypeEnum.OVERFLOW) {
            return DispatchResult.fail("queue", queueName, reason);
        }
        OverflowTypeEnum overflow = group.getOverflowType() == null
                ? OverflowTypeEnum.HANGUP : group.getOverflowType();
        switch (overflow) {
            case IVR -> {
                DispatchResult ivr = resolveIvrTarget(group.getOverflowValue());
                if (!ivr.handled()) {
                    log.warn("[溢出] 队列 {} 想转 IVR，但溢出目标不可用：{}", queueName, ivr.reason());
                    return DispatchResult.fail("queue", queueName, "OVERFLOW_IVR_" + ivr.reason());
                }
                log.info("[溢出] 队列 {} 未接通（{}），转 IVR 路由 {}", queueName, queueStatus, ivr.target());
                return DispatchResult.ok("ivr", ivr.target(), "OVERFLOW_IVR");
            }
            case SKILL_GROUP -> {
                return overflowToQueue(support, group, depth);
            }
            case OUTBOUND -> {
                return overflowToOutbound(support, group);
            }
            default -> {
                log.info("[溢出] 队列 {} 未接通（{}），按配置挂机", queueName, queueStatus);
                return DispatchResult.fail("queue", queueName, "OVERFLOW_HANGUP");
            }
        }
    }

    /**
     * 溢出转技能组：把客户送进另一个组的队列。目标不可用、自指、或溢出链过深时返回未处理，由上层挂断。
     */
    private DispatchResult overflowToQueue(AgiSupport support, CallSkillGroupDO current, int depth) {
        if (depth >= MAX_OVERFLOW_DEPTH) {
            log.warn("[溢出] 队列 {} 溢出链已达上限 {}，停止跳转", current.getQueueName(), MAX_OVERFLOW_DEPTH);
            return DispatchResult.fail("queue", current.getQueueName(), "OVERFLOW_CHAIN_TOO_DEEP");
        }
        Long targetId = parseId(current.getOverflowValue());
        if (targetId == null) {
            return DispatchResult.fail("queue", current.getOverflowValue(), "OVERFLOW_QUEUE_TARGET_INVALID");
        }
        if (targetId.equals(current.getId())) {
            return DispatchResult.fail("queue", String.valueOf(targetId), "OVERFLOW_QUEUE_SELF");
        }
        TargetLookup<CallSkillGroupDO> lookup = lookupRouteTarget("溢出技能组", targetId,
                () -> callSkillGroupDao.getById(targetId),
                () -> TenantBroker.noneAs(() -> callSkillGroupDao.getById(targetId)));
        if (lookup.crossTenant()) {
            return DispatchResult.fail("queue", String.valueOf(targetId), "OVERFLOW_QUEUE_GROUP_CROSS_TENANT");
        }
        CallSkillGroupDO target = lookup.value();
        if (target == null) {
            return DispatchResult.fail("queue", String.valueOf(targetId), "OVERFLOW_QUEUE_GROUP_NOT_FOUND");
        }
        log.info("[溢出] 队列 {} 未接通，转技能组 {}({})", current.getQueueName(), target.getName(), target.getQueueName());
        DispatchResult result = enqueue(support, target, depth + 1);
        return result.handled()
                ? DispatchResult.ok("queue", target.getQueueName(), "OVERFLOW_QUEUE")
                : result;
    }

    /**
     * 溢出转外线：{@code overflow_value} 填完整拨号串（如 {@code PJSIP/90012345678@中继名} 或 {@code SIP/号码}），
     * 缺前缀按 PJSIP 补。不绑定中继表，管理员按实际中继名填写。
     */
    private DispatchResult overflowToOutbound(AgiSupport support, CallSkillGroupDO group) {
        if (Fc.isBlank(group.getOverflowValue())) {
            return DispatchResult.fail("dial", null, "OVERFLOW_OUTBOUND_TARGET_INVALID");
        }
        DispatchResult result = dialTarget(support, group.getOverflowValue().trim(), "PJSIP/", "OUTBOUND_DIAL");
        log.info("[溢出] 队列 {} 转外线 {}，结果 {}", group.getQueueName(), result.target(), result.reason());
        return result.handled()
                ? DispatchResult.ok("dial", result.target(), "OVERFLOW_OUTBOUND")
                : result;
    }

    private DispatchResult dialSip(AgiSupport support, CallRouteDO route) {
        if (Fc.isBlank(route.getRouteValue())) {
            return DispatchResult.fail("dial", null, "SIP_TARGET_INVALID");
        }
        return dialTarget(support, route.getRouteValue().trim(), "SIP/", "SIP_DIAL");
    }

    /**
     * 拨一个完整目标串：已是 PJSIP/ 或 SIP/ 开头就直接用，否则按 defaultPrefix 补。
     * 供 SIP 地址分派（默认 SIP/）与溢出转外线（默认 PJSIP/）共用，reason 前缀由调用方指定。
     */
    private DispatchResult dialTarget(AgiSupport support, String value, String defaultPrefix, String reasonPrefix) {
        String dialTarget = value.startsWith("PJSIP/") || value.startsWith("SIP/") ? value : defaultPrefix + value;
        int result = support.exec("dial", dialTarget + "," + DEFAULT_RING_SECONDS + ",t");
        String dialStatusValue = support.getVariable("DIALSTATUS");
        String dialStatus = Fc.isBlank(dialStatusValue)
                ? "UNKNOWN" : dialStatusValue.trim().toUpperCase();
        log.info("呼入分派拨号：target={}, dialStatus={}, exec={}", dialTarget, dialStatus, result);
        // 同 dialSeat：主叫挂断打断 Dial 时 exec=-1，但 DIALSTATUS=ANSWER 说明对端接过，不能当失败
        if ("ANSWER".equals(dialStatus)) {
            serviceEvalService.evaluate(support, dialTarget);
            return DispatchResult.ok("dial", dialTarget, reasonPrefix + "_ANSWER");
        }
        if (result < 0) {
            return DispatchResult.fail("dial", dialTarget, reasonPrefix + "_ERROR");
        }
        return DispatchResult.fail("dial", dialTarget, reasonPrefix + "_" + dialStatus);
    }

    private Long parseId(String value) {
        if (Fc.isBlank(value)) {
            return null;
        }
        try {
            long id = Long.parseLong(value.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
