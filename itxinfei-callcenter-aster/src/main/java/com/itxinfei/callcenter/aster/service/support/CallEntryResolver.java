package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.service.ICallRouteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 呼叫入口判定。
 * <p>
 * 只做一件事：决定这次呼叫走 IVR 流程，还是走号码业务路由。
 * 显式 {@code routeId} 来自 {@code ivr_call_route}，优先级最高；
 * 没有显式路由时才按被叫号码匹配 {@code call_route}，绝不把两套 ID 混用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallEntryResolver {

    private final ICallRouteService callRouteService;

    public enum Source {
        /** 显式 routeId，执行 ivr_call_route.flow */
        IVR_FLOW,
        /** 按被叫号码命中 call_route */
        NUMBER_ROUTE,
        /** 没有可用入口 */
        NONE
    }

    /**
     * @param ivrRouteId  ivr_call_route.id，仅 IVR_FLOW 有值
     * @param numberRoute call_route，仅 NUMBER_ROUTE 有值
     * @param reason      未命中或失败的稳定原因码
     */
    public record CallPlan(Source source, Long ivrRouteId, CallRouteDO numberRoute, String reason) {

        public static CallPlan ivr(Long routeId) {
            return new CallPlan(Source.IVR_FLOW, routeId, null, null);
        }

        public static CallPlan numberRoute(CallRouteDO route) {
            return new CallPlan(Source.NUMBER_ROUTE, null, route, null);
        }

        public static CallPlan none(String reason) {
            return new CallPlan(Source.NONE, null, null, reason);
        }

        public boolean present() {
            return source != Source.NONE;
        }
    }

    /**
     * @param calledNumber    被叫号码，呼入时是 DID/分机号
     * @param explicitRouteId 拨号计划或上游传入的 routeId
     */
    public CallPlan resolve(String calledNumber, String explicitRouteId) {
        Long routeId = parseRouteId(explicitRouteId);
        if (routeId != null) {
            log.info("呼叫入口：显式 IVR 路由 routeId={}, called={}", routeId, calledNumber);
            return CallPlan.ivr(routeId);
        }
        if (Fc.isNotBlank(explicitRouteId)) {
            log.warn("显式 routeId 不是合法正整数，回退号码路由：routeId={}, called={}", explicitRouteId, calledNumber);
        }
        if (Fc.isBlank(calledNumber)) {
            return CallPlan.none("NO_CALLED_NUMBER");
        }

        CallRouteDO route = callRouteService.match(calledNumber.trim(), CallRouteDirectionEnum.INBOUND.getValue());
        if (route == null) {
            log.warn("呼叫入口：号码未命中 call_route，called={}", calledNumber);
            return CallPlan.none("NO_ROUTE");
        }
        log.info("呼叫入口：命中号码路由 routeId={}, name={}, target={}, called={}",
                route.getId(), route.getName(), route.getRouteType(), calledNumber);
        return CallPlan.numberRoute(route);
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
