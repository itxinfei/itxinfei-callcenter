package com.itxinfei.callcenter.aster.service.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 预测拨号算法：样本不足不动并发，接通率低降并发但不低于最低值，公式命中区间，上下限钳制。
 */
class PacingPlannerTest {

    @Test
    void insufficientSampleKeepsConfiguredConcurrency() {
        // 刚启动只有 3 条结果，不猜：维持固定并发
        assertEquals(4, PacingPlanner.plan(4, 30, 0.5, 60, 0, 3, 1));
        assertEquals(PacingPlanner.MIN_SAMPLE, 5);
    }

    @Test
    void nanAnswerRateKeepsConfiguredConcurrency() {
        // 样本量够但接通率为空（比如都还没关联上通话记录）也不能动
        assertEquals(4, PacingPlanner.plan(4, 30, Double.NaN, 60, 0, 10, 1));
    }

    @Test
    void hitsFormulaMidRange() {
        // 30 通/时 × 60 秒 / 3600 / 0.3 = 1.67 → 2 路
        assertEquals(2, PacingPlanner.plan(10, 30, 0.3, 60, 0, 20, 1));
    }

    @Test
    void lowAnswerRateLowersConcurrency() {
        // 同样目标，接通率只有一成 → 5 路
        assertEquals(5, PacingPlanner.plan(10, 30, 0.1, 60, 0, 20, 1));
    }

    @Test
    void neverBelowMinConcurrency() {
        // 算出来只有 1 路也保底 4 路，避免接通率抖动把任务压停
        assertEquals(4, PacingPlanner.plan(10, 10, 0.5, 60, 0, 20, 4));
    }

    @Test
    void clampedToConfiguredMax() {
        // 建议 4 路但任务只配了 3 路，不能超
        assertEquals(3, PacingPlanner.plan(3, 100, 0.5, 60, 0, 20, 1));
    }

    @Test
    void answerRateFlooredAtFivePercent() {
        // 1% 按 5% 兜底：0.5/0.05=10，而不是 50 撞满上限
        assertEquals(10, PacingPlanner.plan(20, 30, 0.01, 60, 0, 20, 1));
        assertEquals(0.05, PacingPlanner.RATE_FLOOR);
    }

    @Test
    void nullTalkFallsBackToDefault() {
        // 时长缺失按默认 60 秒，与有值时同结果
        assertEquals(2, PacingPlanner.plan(10, 30, 0.3, null, 0, 20, 1));
        assertEquals(2, PacingPlanner.plan(10, 30, 0.3, -1, 0, 20, 1));
        assertEquals(PacingPlanner.DEFAULT_TALK_SECONDS, 60);
    }

    @Test
    void zeroTargetUsesDefaultHourly() {
        assertEquals(2, PacingPlanner.plan(10, 0, 0.3, 60, 0, 20, 1));
        assertEquals(PacingPlanner.DEFAULT_TARGET_HOURLY, 30);
    }

    @Test
    void negativeGapTreatedAsZero() {
        // 间隔取负值不参与计算，按 0 处理
        assertEquals(2, PacingPlanner.plan(10, 30, 0.3, 60, -5, 20, 1));
    }

    @Test
    void minConcurrencyAboveMaxIsIgnored() {
        // 最低并发比上限还大时以上限为准
        assertEquals(3, PacingPlanner.plan(3, 10, 0.5, 60, 0, 20, 9));
    }
}
