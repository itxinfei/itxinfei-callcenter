package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.FullBusyTypeEnum;
import com.itxinfei.callcenter.aster.constants.OverflowTypeEnum;
import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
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
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InboundRouteDispatcher {

    private static final int DEFAULT_RING_SECONDS = 30;

    /** 溢出链最大跳数：A 溢出到 B、B 又溢出回 A 这类互溢会死循环，超过即停止并交回上层挂断 */
    private static final int MAX_OVERFLOW_DEPTH = 3;

    /**
     * 客户在队列里的最长等待秒数（Dial 到 Local 队列腿的 timeout）。
     * 到点强制结束排队，按未接通处理：该溢出就溢出，该挂机就先放提示音再挂。
     */
    private static final int QUEUE_WAIT_SECONDS = 300;

    /** 排队没人接时的兜底提示音：Asterisk sounds 目录下的录音名（不含扩展名） */
    private static final String QUEUE_BUSY_PROMPT = "queue-busy";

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

        // 签出（OFFLINE）只改库状态、压下队列派单，话机本身还注册着；直转某个坐席不走队列，
        // 少了这道校验就会出现"人下班了，打他号码照样响铃接通"——按坐席不在岗处理
        if (seat.getStatus() == null || seat.getStatus() == SeatStatusEnum.OFFLINE) {
            log.info("呼入分派坐席：seatId={}, extension={}, 坐席未签入（status={}），按未接听处理",
                    seatId, seat.getExtension(), seat.getStatus());
            return DispatchResult.fail("dial", endpointId, "SEAT_OFFLINE");
        }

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
        // 队列跑在独立的 Local 腿（dialplan [queue-leg]）上，客户腿留在 Dial 里等。
        // 如果直接把 Queue 执行在客户腿上，队列一结束 dialplan 就走到 Hangup，客户通道当场断开，
        // 全忙溢出和"先放提示音再挂"都没机会执行（实测 AGI 会收到 HANGUP，通道已死）。
        // 等待时长用技能组的排队超时（timeOut）：到点挂掉 Local 队列腿，客户腿回到 AGI 走溢出
        int waitSeconds = group.getTimeOut() == null || group.getTimeOut() <= 0
                ? QUEUE_WAIT_SECONDS : group.getTimeOut();
        String target = "Local/q" + queueName + "@queue-leg";
        int result = support.exec("dial", target + "," + waitSeconds + ",t");
        String dialStatusValue = support.getVariable("DIALSTATUS");
        String dialStatus = Fc.isBlank(dialStatusValue)
                ? "UNKNOWN" : dialStatusValue.trim().toUpperCase();
        log.info("呼入分派队列：groupId={}, queue={}, target={}, dialStatus={}, exec={}, depth={}",
                group.getId(), queueName, target, dialStatus, result, depth);

        if ("ANSWER".equals(dialStatus)) {
            // 坐席接起了。坐席接口写在 Local 腿的 MEMBERINTERFACE 里，队列腿收尾时已转存全局变量，这里读不到通道变量
            TransferGranter.rememberAgent(support.channel(), queueAgent(support));
            serviceEvalService.evaluate(support, queueName);
            return DispatchResult.ok("queue", queueName, "QUEUE_ANSWER");
        }
        // 主叫在排队期间挂断：通道已失，溢出无从谈起
        if (support.isHangup()) {
            return DispatchResult.ok("queue", queueName, "QUEUE_CALLER_HANGUP");
        }
        return handleMissed(support, group, queueName, dialStatus, "FALSE", depth);
    }

    /**
     * 排队没人接、又没配溢出时，挂机前给客户听一句提示音。
     * <p>播的是 Asterisk 本地录音 {@code queue-busy}（sounds 目录），不走 TTS：
     * TTS 依赖媒体流与第三方合成服务，这套环境里客户端为空、放出来是静音，挂机前等于没提示。
     * 正式话术由运维替换 {@code /var/lib/asterisk/sounds/queue-busy.wav} 即可，文件名不变。</p>
     */
    private void playBusyPrompt(AgiSupport support) {
        if (support.isHangup()) {
            return;
        }
        try {
            int played = support.exec("playback", QUEUE_BUSY_PROMPT);
            log.info("排队提示音播放完成：file={}, result={}", QUEUE_BUSY_PROMPT, played);
        } catch (Exception exception) {
            log.warn("排队提示音播放失败：{}", exception.getMessage());
        }
    }

    /**
     * 取本次队列接听的坐席接口。
     * <p>队列跑在 Local 腿上，客户腿自己的 MEMBERINTERFACE 永远是空的；
     * queue-leg 在 Queue 结束后把接口写进全局变量 {@code XF_QUEUE_AGENT_<linkedid>}，
     * 这里按本通道的 LINKEDID 读回来。</p>
     */
    private String queueAgent(AgiSupport support) {
        try {
            // LINKEDID 是函数不是通道变量，AGI 读 "LINKEDID" 拿不到；客户腿是整通电话的根腿，
            // 实测 cdr 里客户腿 uniqueid 与 linkedid 相同，queue-leg 那边也是按这个值写的 key
            String key = support.getUniqueId();
            if (Fc.isBlank(key)) {
                return null;
            }
            // AGI 侧读全局变量的写法在不同版本上表现不一，三种都试一遍，谁先给出值就用谁
            String[] probes = {
                    support.getVariable("GLOBAL(XF_QUEUE_AGENT_" + key + ")"),
                    support.getVariable("${GLOBAL(XF_QUEUE_AGENT_" + key + ")}"),
                    support.getVariable("XF_QUEUE_AGENT_" + key)
            };
            log.info("队列坐席变量探测：key={}, global={}, expr={}, plain={}",
                    key, probes[0], probes[1], probes[2]);
            for (String probe : probes) {
                if (Fc.isNotBlank(probe) && !"<null>".equalsIgnoreCase(probe.trim())) {
                    // 通道值形如 PJSIP/3001-000001fa，取分机号留到外面清洗
                    return probe.trim();
                }
            }
            return null;
        } catch (Exception exception) {
            log.warn("读取队列接听坐席失败：{}", exception.getMessage());
            return null;
        }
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
            // 没配溢出的组：排队没人接就直接挂了，客户什么都听不到，先补一句提示音再挂
            playBusyPrompt(support);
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
                playBusyPrompt(support);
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
