package com.itxinfei.callcenter.aster.service.guard;

import com.itxinfei.callcenter.aster.config.OutboundGuardProperties;
import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.aster.pojo.dto.DncCheckResult;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
import com.itxinfei.callcenter.aster.service.IInterceptLogService;
import com.itxinfei.callcenter.aster.service.IQuietPeriodService;
import com.itxinfei.callcenter.aster.service.billing.IBudgetService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.Duration;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;

/**
 * 外呼发起前守卫：手动外呼与预测外呼共用一个判定链（docs/74 §〇）。
 * <p>顺序：人工覆盖 → 全局 DNC → 租户 DNC（三者由 {@link ICallDncService#check} 一次完成）
 * → 预算停呼（{@link IBudgetService#shouldStop}，达 100% 且允许停呼才拦）→ 禁呼时段 → 建连限流。任一环节命中即拦截并写 call_intercept_log。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboundCallGuard {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 无租户上下文时（定时任务）的兜底租户编码 */
    private static final String DEFAULT_TENANT_CODE = "000000";

    private final ICallDncService callDncService;
    private final IQuietPeriodService quietPeriodService;
    private final IBudgetService budgetService;
    private final IInterceptLogService interceptLogService;
    private final FixedWindowRateLimiter rateLimiter;
    private final OutboundGuardProperties properties;

    /**
     * 判定一次外呼是否放行。
     * <p>本方法只读判定 + 写拦截记录，不产生任何外呼副作用。</p>
     */
    public GuardDecision check(GuardContext context) {
        if (!properties.isEnabled()) {
            return GuardDecision.allow();
        }
        GuardContext ctx = context.toBuilder()
                .tenantCode(Fc.isBlank(context.getTenantCode()) ? DEFAULT_TENANT_CODE : context.getTenantCode())
                .build();

        // 1) 禁呼名单三层判定（覆盖 / 全局 / 租户）
        DncCheckResult dnc = callDncService.check(ctx.getPhone(), ctx.getTenantCode());
        if (dnc.isBlocked()) {
            return block(ctx, InterceptRuleEnum.DNC, dnc.getRuleLevel(), dnc.getReason());
        }

        // 2) 预算停呼：当月花费达 100% 且预算允许停呼时拦截（未配预算/读不到一律放行）
        if (properties.isBudgetStopEnabled()) {
            String month = YearMonth.now(ZONE).toString();
            if (budgetService.shouldStop(ctx.getTenantCode(), month)) {
                return block(ctx, InterceptRuleEnum.BUDGET_STOP, "TENANT",
                        "本月外呼预算已耗尽（" + month + "），停止发起");
            }
        }

        // 3) 禁呼时段
        if (properties.isQuietPeriodEnabled()) {
            LocalTime now = LocalTime.now(ZONE);
            Optional<CallQuietPeriodVO> quiet = quietPeriodService.currentQuietPeriod(ctx.getTenantCode(), now);
            if (quiet.isPresent()) {
                CallQuietPeriodVO period = quiet.get();
                return block(ctx, InterceptRuleEnum.QUIET_PERIOD, "TENANT",
                        "处于禁呼时段 " + period.getStartTime() + "~" + period.getEndTime());
            }
        }

        // 4) 建连限流（进程内固定窗口，单实例口径）
        if (properties.isRateLimitEnabled()
                && !rateLimiter.tryAcquire(properties.getMaxCallsPerMinute(), Duration.ofMinutes(1))) {
            return block(ctx, InterceptRuleEnum.RATE_LIMIT, "GLOBAL",
                    "超过建连限流阈值 " + properties.getMaxCallsPerMinute() + "/分钟");
        }

        return GuardDecision.allow();
    }

    private GuardDecision block(GuardContext ctx, InterceptRuleEnum ruleType, String ruleLevel, String reason) {
        GuardDecision decision = GuardDecision.block(ruleType, ruleLevel, reason);
        interceptLogService.record(ctx, decision);
        log.info("[外呼守卫] 拦截 scene={} tenant={} phone={} rule={}/{} reason={}",
                ctx.getScene(), ctx.getTenantCode(), ctx.getPhone(), ruleType.getValue(), ruleLevel, reason);
        return decision;
    }
}
