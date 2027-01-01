package com.itxinfei.callcenter.aster.handler;

import cn.hutool.core.date.DateUtil;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteProcessEnum;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.handler.nodes.granter.TransferGranter;
import com.itxinfei.callcenter.aster.handler.service.AgiSupportImpl;
import com.itxinfei.callcenter.aster.pojo.UserIntent;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.service.IvrService;
import com.itxinfei.callcenter.aster.service.impl.CallRecordRecorder;
import com.itxinfei.callcenter.aster.service.support.CallEntryResolver;
import com.itxinfei.callcenter.aster.service.support.InboundDidGuard;
import com.itxinfei.callcenter.aster.service.support.InboundRouteDispatcher;
import com.itxinfei.callcenter.aster.utils.AsteriskChannelName;
import com.itxinfei.callcenter.aster.utils.RecordUtil;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.live.AsteriskQueue;
import org.asteriskjava.live.AsteriskServer;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.agi.annotation.Agi;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.AgiAbstractScript;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.internal.utils.AgiContext;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static com.itxinfei.callcenter.aster.constants.VariableNameEnum.*;
import static org.asteriskjava.live.QueueMemberState.DEVICE_NOT_INUSE;

/**
 * 呼叫 AGI 入口。
 * <p>
 * 显式 routeId 继续执行 ivr_call_route 流程；没有 routeId 的呼入按被叫号码匹配
 * call_route，再交给 {@link InboundRouteDispatcher} 分派到坐席、技能组或 SIP。
 * 两套路由 ID 不互相冒充，未命中时保留稳定原因码并挂断。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Agi(value = "call.agi", support = AgiSupportImpl.class)
@Component
@RequiredArgsConstructor
public class AgiHandler extends AgiAbstractScript {

    /**
     * 呼入走不到任何流程时给客户的提示音（Asterisk sounds 目录里的录音名，不带扩展名）。
     * 号码没配路由、路由指向的流程被删或没发布，原先都是直接挂断，客户只听到一声静音，
     * 分不清是打错号还是系统故障。录音格式与其它提示音一致：8000Hz / 16bit / 单声道。
     */
    private static final String CALL_UNREACHABLE_PROMPT = "call-unreachable";

    private final IProcessService processService;
    private final IvrService ivrService;
    private final EndpointsDao endpointsDao;
    private final RedissonClient redissonClient;
    private final CallEntryResolver callEntryResolver;
    private final InboundRouteDispatcher inboundRouteDispatcher;
    private final InboundDidGuard inboundDidGuard;
    /** 通话记录骨架：智能体链路在 ProcessServiceImpl 里落库，这里只负责 IVR / 号码路由链路 */
    private final CallRecordRecorder callRecordRecorder;
    @Lazy
    @Autowired
    private AsteriskServer asteriskServer;

    @Override
    public void hangup(final AgiSupport agiSupport) {
        // 中断主线程
        log.info("电话挂断了,挂断线程=={}", agiSupport.getName());

        agiSupport.thread().interrupt();
        AgiContext.clear(agiSupport.channel());
    }

    @Override
    @SneakyThrows(Exception.class)
    public void service(final AgiSupport agiSupport) {
        String endpointName = AsteriskChannelName.endpointOf(agiSupport.channel().getName());
        EndpointsDO endpoint = endpointsDao.getById(endpointName);
        if (endpoint == null || Fc.isBlank(endpoint.getTenantid())) {
            log.error("呼入端点不存在或缺少租户配置：channel={}, endpoint={}", agiSupport.channel().getName(), endpointName);
            agiSupport.hangup();
            return;
        }

        String paramsId = agiSupport.getVariable(PARAMS.getName());
        Map<String, Object> outParams = null;
        if (Fc.isNotBlank(paramsId)) {
            outParams = redissonClient.<Map<String, Object>>getBucket("call:variable:" + paramsId).getAndDelete();
            log.info("外呼初始参数===={}===>>{}", paramsId, outParams);
        }
        final Map<String, Object> callParams = outParams;

        TenantBroker.runAs(endpoint.getTenantid(), tenantCode -> {

            // 1=呼入 2=呼出；只有呼入才做 DID 租户判定，呼出被叫号码不是 DID
            Integer type = Fc.toInt(agiSupport.getCallType(), CallRouteProcessEnum.INTEND.getValue());
            InboundDidGuard.Result didResult = null;
            if (CallRouteProcessEnum.INTEND.getValue().equals(type)) {
                // 先做入站租户与 DID 判定，拒绝时不录音、不应答，避免先接通再挂断
                String called = calledNumber(agiSupport);
                String channelTenant = agiSupport.getVariable("ITXINFEI_CALLCENTER_TENANT");
                didResult = inboundDidGuard.resolve(called, endpointName,
                        endpoint.getTenantid(), channelTenant);
                agiSupport.setVariable("ITXINFEI_CALLCENTER_DID_RESULT", didResult.reason());
                if (didResult.did() != null) {
                    agiSupport.setVariable("ITXINFEI_CALLCENTER_DID_ID", String.valueOf(didResult.did().getId()));
                }
                if (!didResult.allowed()) {
                    log.warn("呼入 DID 判定拒绝：uniqueid={}, channel={}, endpoint={}, called={}, caller={}, tenant={}, reason={}",
                            agiSupport.getUniqueId(), agiSupport.channel().getName(), endpointName, called,
                            agiSupport.getPhone(), didResult.tenant(), didResult.reason());
                    agiSupport.hangup();
                    return;
                }
                if (Fc.isBlank(channelTenant)) {
                    agiSupport.setVariable("ITXINFEI_CALLCENTER_TENANT", didResult.tenant());
                }
                log.info("呼入 DID 判定通过：uniqueid={}, endpoint={}, called={}, tenant={}, didId={}, routeId={}, reason={}",
                        agiSupport.getUniqueId(), endpointName, called, didResult.tenant(),
                        didResult.did() == null ? null : didResult.did().getId(),
                        didResult.route() == null ? null : didResult.route().getId(), didResult.reason());
            }

            // 开始录音
            String mixMonitorId = agiSupport.mixMonitor(RecordUtil.getServerRecord());
            agiSupport.setVariable(VariableNameEnum.RECORD_ID.getName(), mixMonitorId);

            // 接通电话
            agiSupport.answer();

            // 先查看是否是智能体通话
            AgiSupportImpl agiSupportImpl = (AgiSupportImpl) agiSupport;
            if (agiSupportImpl.isAgent()) {
                String agentId = agiSupport.getVariable(AGENT_ID.getName());
                processService.realtime(agentId, agiSupport, callParams);
                return;
            }

            // 来电手机号存到全局变量
            AgiContext.cache(agiSupport.channel()).put("callerNum", agiSupport.getPhone());
            AgiContext.cache(agiSupport.channel()).put("timestart", DateUtil.date());
            AgiContext.cache(agiSupport.channel()).put("callType", type);
            AgiContext.cache(agiSupport.channel()).put("callId", agiSupport.getUniqueId());
            AgiContext.cache(agiSupport.channel()).put("kfNum", countIdleAgents());
            if (callParams != null) {
                AgiContext.cache(agiSupport.channel()).put(PARAMS.getName(), callParams);
            }

            String explicitRouteId = agiSupport.getVariable(ROUTE_ID.getName());
            if (Fc.isBlank(explicitRouteId)) {
                explicitRouteId = agiSupport.request().getParameter(ROUTE_ID.getName());
            }
            CallRouteDO didRoute = didResult == null ? null : didResult.route();
            CallEntryResolver.CallPlan plan;
            try {
                plan = resolvePlan(type, agiSupport, explicitRouteId, didRoute);
            } catch (Exception exception) {
                log.error("呼叫入口判定失败，挂断：uniqueid={}, called={}, error={}",
                        agiSupport.getUniqueId(), calledNumber(agiSupport), exception.getMessage(), exception);
                agiSupport.hangup();
                return;
            }
            log.info("呼叫入口判定：type={}, called={}, source={}, routeId={}, didRouteId={}, reason={}",
                    type, calledNumber(agiSupport), plan.source(), plan.ivrRouteId(),
                    didRoute == null ? null : didRoute.getId(), plan.reason());

            // 非智能体链路（IVR / 号码路由）也落通话记录骨架，后台通话记录才能看到每一通电话
            CallInfoDO callRecord = callRecordRecorder.begin(agiSupport, plan.ivrRouteId());
            try {
                if (plan.source() == CallEntryResolver.Source.IVR_FLOW) {
                    try {
                        executeIvr(agiSupport, type, plan.ivrRouteId());
                    } catch (Exception exception) {
                        log.error("执行 IVR 流程异常，挂断：uniqueid={}, routeId={}, error={}",
                                agiSupport.getUniqueId(), plan.ivrRouteId(), exception.getMessage(), exception);
                        agiSupport.hangup();
                    }
                    return;
                }
                if (plan.source() == CallEntryResolver.Source.NUMBER_ROUTE) {
                    dispatchNumberRoute(agiSupport, plan.numberRoute());
                    return;
                }

                log.warn("[{}]{}未命中呼入路由：reason={}", PhoneMasker.mask(agiSupport.getPhone()), agiSupport.channel().getName(), plan.reason());
                // 客户拨了一个没配路由的号码：先播「暂时无法接通」再挂，别让客户只听到静音
                agiSupport.playback(CALL_UNREACHABLE_PROMPT);
                agiSupport.hangup();
            } finally {
                // 分派结局是"没人接"时先打标记：客户听了排队音乐但始终没人服务，
                // 话单不能记成正常接通，否则未接通率统计失真
                if (unansweredDispatch(agiSupport)) {
                    callRecord.setHangupState(CallHangStateEnum.UN_ANSWER);
                }
                // 转人工成功的标记由 TransferGranter 写在通道缓存里，收尾时读出来，否则统计里的转人工数永远是 0
                callRecordRecorder.finish(callRecord, TransferGranter.isTransferred(agiSupport.channel()),
                        TransferGranter.lastAgentExtension(agiSupport.channel()),
                        TransferGranter.transferredTime(agiSupport.channel()));
            }
        });

    }

    private CallEntryResolver.CallPlan resolvePlan(Integer type, AgiSupport agiSupport, String explicitRouteId,
                                                   CallRouteDO didRoute) {
        if (CallRouteProcessEnum.INTEND.getValue().equals(type)) {
            Long explicitId = parseRouteId(explicitRouteId);
            if (explicitId != null) {
                return CallEntryResolver.CallPlan.ivr(explicitId);
            }
            if (Fc.isNotBlank(explicitRouteId)) {
                log.warn("显式 routeId 不是合法正整数，改用 DID 绑定路由或号码匹配：routeId={}", explicitRouteId);
            }
            if (didRoute != null) {
                return CallEntryResolver.CallPlan.numberRoute(didRoute);
            }
            return callEntryResolver.resolve(calledNumber(agiSupport), null);
        }
        Long routeId = parseRouteId(explicitRouteId);
        if (routeId == null) {
            return CallEntryResolver.CallPlan.none("NO_ROUTE");
        }
        return CallEntryResolver.CallPlan.ivr(routeId);
    }

    private void executeIvr(AgiSupport agiSupport, Integer type, Long routeId) {
        CallRouteProcessEnum processEnum = CallRouteProcessEnum.valueOf(type);
        log.info("执行 IVR 流程：phone={}, type={}, routeId={}", PhoneMasker.mask(agiSupport.getPhone()), processEnum.getName(), routeId);
        if (!processService.existsFlowById(routeId, processEnum)) {
            log.warn("[{}]未查找到流程，播提示音后挂断.......", PhoneMasker.mask(agiSupport.getPhone()));
            agiSupport.playback(CALL_UNREACHABLE_PROMPT);
            agiSupport.hangup();
            return;
        }
        List<? extends UserIntent.Node> flowObj = processService.findCompleteFlow(routeId);
        ivrService.executeNode(agiSupport, flowObj);
    }

    private void dispatchNumberRoute(AgiSupport agiSupport, CallRouteDO route) {
        String called = calledNumber(agiSupport);
        String targetType = route.getRouteType() == null ? "UNKNOWN" : route.getRouteType().name();
        AgiContext.cache(agiSupport.channel()).put("itxinfeiRouteId", route.getId());
        AgiContext.cache(agiSupport.channel()).put("itxinfeiRouteTarget", targetType);
        agiSupport.setVariable("ITXINFEI_CALLCENTER_ROUTE_ID", String.valueOf(route.getId()));
        agiSupport.setVariable("ITXINFEI_CALLCENTER_ROUTE_TARGET", targetType);

        InboundRouteDispatcher.DispatchResult result;
        try {
            result = inboundRouteDispatcher.dispatch(agiSupport, route);
        } catch (Exception exception) {
            log.error("呼入路由分派异常，挂断：uniqueid={}, routeId={}, target={}, error={}",
                    agiSupport.getUniqueId(), route.getId(), route.getRouteValue(), exception.getMessage(), exception);
            AgiContext.cache(agiSupport.channel()).put("itxinfeiRouteResult", "DISPATCH_ERROR");
            agiSupport.setVariable("ITXINFEI_CALLCENTER_ROUTE_RESULT", "DISPATCH_ERROR");
            agiSupport.hangup();
            return;
        }
        AgiContext.cache(agiSupport.channel()).put("itxinfeiRouteResult", result.reason());
        agiSupport.setVariable("ITXINFEI_CALLCENTER_ROUTE_RESULT", result.reason());
        // 这里必须用进来时缓存的来电号：Dial 期间主叫可能已挂断，再查一次库会被中断线程打断成 SQLException
        Object cachedCaller = AgiContext.cache(agiSupport.channel()).get("callerNum");
        log.info("呼入路由命中记录：uniqueid={}, linkedid={}, caller={}, called={}, routeId={}, routeName={}, " +
                        "targetType={}, targetValue={}, action={}, target={}, handled={}, reason={}",
                agiSupport.getUniqueId(), agiSupport.getVariable("LINKEDID"), cachedCaller, called,
                route.getId(), route.getName(), targetType, route.getRouteValue(),
                result.action(), result.target(), result.handled(), result.reason());

        if (result.handled() && "ivr".equals(result.action())) {
            Long ivrRouteId = parseRouteId(result.target());
            if (ivrRouteId == null) {
                log.warn("呼入 IVR 目标解析失败：routeId={}, target={}", route.getId(), result.target());
                agiSupport.hangup();
                return;
            }
            try {
                executeIvr(agiSupport, CallRouteProcessEnum.INTEND.getValue(), ivrRouteId);
            } catch (Exception exception) {
                log.error("执行号码路由指向的 IVR 流程异常，挂断：uniqueid={}, callRouteId={}, ivrRouteId={}, error={}",
                        agiSupport.getUniqueId(), route.getId(), ivrRouteId, exception.getMessage(), exception);
                agiSupport.hangup();
            }
            return;
        }
        if (!result.handled()) {
            agiSupport.hangup();
        }
    }

    /**
     * 号码路由分派结局是不是"没人服务到客户"。
     * <p>只认明确未接通的结局（排队超时/全忙/空队列/坐席无应答/全忙溢出失败等），
     * 接通（*_ANSWER、QUEUE_CONTINUE）和转进 IVR 语音流程都算服务到了，不动话单状态。</p>
     */
    private boolean unansweredDispatch(AgiSupport agiSupport) {
        try {
            Object cached = AgiContext.cache(agiSupport.channel()).get("itxinfeiRouteResult");
            if (cached == null) {
                return false;
            }
            String value = String.valueOf(cached).trim().toUpperCase();
            if (Fc.isBlank(value) || value.endsWith("_ANSWER") || "QUEUE_CONTINUE".equals(value)
                    || "OVERFLOW_IVR".equals(value) || "IVR_READY".equals(value)
                    || "OVERFLOW_OUTBOUND".equals(value) || "OVERFLOW_QUEUE".equals(value)) {
                return false;
            }
            return value.startsWith("QUEUE_") || value.startsWith("DIAL_")
                    || value.startsWith("OVERFLOW_") || value.startsWith("DISPATCH_");
        } catch (Exception exception) {
            log.warn("判定分派结局失败，按接通处理：uniqueid={}, error={}", agiSupport.getUniqueId(), exception.getMessage());
            return false;
        }
    }

    /**
     * 兼容旧流程里的 kfNum 变量；AMI 不可用时返回 0，不让统计失败拖垮呼叫。
     */
    private int countIdleAgents() {
        try {
            Collection<AsteriskQueue> queues = asteriskServer.getQueues();
            AtomicReference<Integer> kfNum = new AtomicReference<>(0);
            queues.forEach(asteriskQueue -> {
                if (asteriskQueue != null && Fc.isNotEmpty(asteriskQueue.getMembers())) {
                    kfNum.updateAndGet(v -> Math.toIntExact(v + asteriskQueue.getMembers().stream().filter(asteriskQueueMember -> {
                        boolean is = DEVICE_NOT_INUSE.equals(asteriskQueueMember.getState()) && !asteriskQueueMember.isPaused();
                        if (is) {
                            return !processService.isPaused(asteriskQueue.getName(), asteriskQueueMember.getLocation());
                        }
                        return false;
                    }).count()));
                }
            });
            return kfNum.get();
        } catch (Exception exception) {
            log.warn("读取 AMI 队列空闲坐席失败，kfNum 置 0：{}", exception.getMessage());
            return 0;
        }
    }

    private String calledNumber(AgiSupport agiSupport) {
        String extension = agiSupport.request().getExtension();
        if (Fc.isNotBlank(extension)) {
            return extension.trim();
        }
        return agiSupport.getVariable("EXTEN");
    }

    private Long parseRouteId(String value) {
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
