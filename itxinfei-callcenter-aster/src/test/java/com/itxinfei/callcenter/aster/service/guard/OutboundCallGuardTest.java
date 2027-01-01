package com.itxinfei.callcenter.aster.service.guard;

import com.itxinfei.callcenter.aster.config.OutboundGuardProperties;
import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.aster.pojo.dto.DncCheckResult;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
import com.itxinfei.callcenter.aster.service.IInterceptLogService;
import com.itxinfei.callcenter.aster.service.IQuietPeriodService;
import com.itxinfei.callcenter.aster.service.billing.IBudgetService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 守卫判定链：名单 → 禁呼时段 → 限流；命中写拦截记录、放行不写。
 *
 * @author itxinfei（心飞为你飞）
 */
class OutboundCallGuardTest {

    private final ICallDncService dncService = mock(ICallDncService.class);
    private final IQuietPeriodService quietPeriodService = mock(IQuietPeriodService.class);
    private final IBudgetService budgetService = mock(IBudgetService.class);
    private final IInterceptLogService interceptLogService = mock(IInterceptLogService.class);
    private final FixedWindowRateLimiter rateLimiter = mock(FixedWindowRateLimiter.class);
    private final OutboundGuardProperties properties = new OutboundGuardProperties();

    private final OutboundCallGuard guard = new OutboundCallGuard(dncService, quietPeriodService,
            budgetService, interceptLogService, rateLimiter, properties);

    private GuardContext ctx() {
        return GuardContext.builder()
                .scene(GuardContext.SCENE_MANUAL)
                .tenantCode("000001")
                .phone("13800001234")
                .operator(9L)
                .build();
    }

    @Test
    void dncBlockShortCircuitsAndWritesLog() {
        when(dncService.check(any(), any())).thenReturn(DncCheckResult.block("GLOBAL", "命中全局禁呼名单"));
        when(quietPeriodService.currentQuietPeriod(any(), any())).thenReturn(Optional.empty());
        when(rateLimiter.tryAcquire(anyInt(), any())).thenReturn(true);

        GuardDecision decision = guard.check(ctx());

        assertFalse(decision.isAllowed());
        assertTrue(decision.getRuleType() == InterceptRuleEnum.DNC);
        // 命中即返回，不再看时段与限流
        verify(quietPeriodService, never()).currentQuietPeriod(any(), any());
        ArgumentCaptor<GuardContext> logCtx = ArgumentCaptor.forClass(GuardContext.class);
        verify(interceptLogService).record(logCtx.capture(), eq(decision));
        org.junit.jupiter.api.Assertions.assertEquals("000001", logCtx.getValue().getTenantCode());
    }

    @Test
    void quietPeriodBlocksWithReadableReason() {
        when(dncService.check(any(), any())).thenReturn(DncCheckResult.allow());
        CallQuietPeriodVO hit = new CallQuietPeriodVO();
        hit.setStartTime("21:00");
        hit.setEndTime("09:00");
        when(quietPeriodService.currentQuietPeriod(any(), any())).thenReturn(Optional.of(hit));

        GuardDecision decision = guard.check(ctx());

        assertFalse(decision.isAllowed());
        assertTrue(decision.getRuleType() == InterceptRuleEnum.QUIET_PERIOD);
        assertTrue(decision.getReason().contains("21:00~09:00"));
        verify(rateLimiter, never()).tryAcquire(anyInt(), any());
    }

    @Test
    void rateLimitBlocksAfterDncAndQuietPass() {
        when(dncService.check(any(), any())).thenReturn(DncCheckResult.allow());
        when(quietPeriodService.currentQuietPeriod(any(), any())).thenReturn(Optional.empty());
        when(rateLimiter.tryAcquire(eq(60), eq(Duration.ofMinutes(1)))).thenReturn(false);

        GuardDecision decision = guard.check(ctx());

        assertFalse(decision.isAllowed());
        assertTrue(decision.getRuleType() == InterceptRuleEnum.RATE_LIMIT);
    }

    @Test
    void budgetStopBlocksBeforeQuietPeriod() {
        when(dncService.check(any(), any())).thenReturn(DncCheckResult.allow());
        when(budgetService.shouldStop(eq("000001"), any())).thenReturn(true);

        GuardDecision decision = guard.check(ctx());

        assertFalse(decision.isAllowed());
        assertTrue(decision.getRuleType() == InterceptRuleEnum.BUDGET_STOP);
        verify(quietPeriodService, never()).currentQuietPeriod(any(), any());
        verify(rateLimiter, never()).tryAcquire(anyInt(), any());
    }

    @Test
    void disabledBudgetStopDoesNotQueryBudget() {
        properties.setBudgetStopEnabled(false);
        when(dncService.check(any(), any())).thenReturn(DncCheckResult.allow());
        when(quietPeriodService.currentQuietPeriod(any(), any())).thenReturn(Optional.empty());
        when(rateLimiter.tryAcquire(anyInt(), any())).thenReturn(true);

        assertTrue(guard.check(ctx()).isAllowed());
        verify(budgetService, never()).shouldStop(any(), any());
    }

    @Test
    void allPassAllowsAndWritesNothing() {
        when(dncService.check(any(), any())).thenReturn(DncCheckResult.allow());
        when(quietPeriodService.currentQuietPeriod(any(), any())).thenReturn(Optional.empty());
        when(rateLimiter.tryAcquire(anyInt(), any())).thenReturn(true);

        assertTrue(guard.check(ctx()).isAllowed());
        verify(interceptLogService, never()).record(any(), any());
    }

    @Test
    void disabledGuardSkipsEverything() {
        properties.setEnabled(false);

        assertTrue(guard.check(ctx()).isAllowed());
        verify(dncService, never()).check(any(), any());
    }
}
