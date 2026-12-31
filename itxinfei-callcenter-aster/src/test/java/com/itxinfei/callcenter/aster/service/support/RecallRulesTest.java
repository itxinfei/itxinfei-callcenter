package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.json.JSONUtil;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.ReCallRule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分级重呼策略的解析与判定。
 *
 * <p>重呼是外呼任务里最容易「一改就错」的一段：空号该多打几次、忙线该隔久一点，
 * 这些阈值全在这里判，所以每条规则的组合都由测试钉住。</p>
 */
class RecallRulesTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 14, 0);

    @Test
    void policyJsonWinsOverLegacyFields() {
        OutTaskDO task = legacyEnabledTask();
        // 旧字段说「所有结果都 2 次 / 30 分钟」，新策略说空号 3 次 / 15 分钟
        task.setReCallPolicy(JSONUtil.toJsonStr(List.of(
                new ReCallRule(CallHangStateEnum.EMPTY.getValue(), 3, 15),
                new ReCallRule(CallHangStateEnum.BUSY.getValue(), 1, 60))));

        RecallRules rules = RecallRules.of(task);

        assertEquals(2, rules.rules().size());
        // times=3 表示「最多再呼 3 次」：已拨 3 次（首拨 + 2 次重呼）还能呼第 3 次，第 4 次起停
        assertTrue(rules.canRecall(CallHangStateEnum.EMPTY.getValue(), 3, NOW.minusMinutes(16), NOW));
        assertFalse(rules.canRecall(CallHangStateEnum.EMPTY.getValue(), 4, NOW.minusMinutes(60), NOW));
        // 忙线只有 1 次机会，跟旧字段的 2 次无关
        assertTrue(rules.canRecall(CallHangStateEnum.BUSY.getValue(), 1, NOW.minusMinutes(61), NOW));
        assertFalse(rules.canRecall(CallHangStateEnum.BUSY.getValue(), 2, NOW.minusMinutes(999), NOW));
    }

    @Test
    void fallsBackToLegacyUniformThresholds() {
        OutTaskDO task = legacyEnabledTask();

        RecallRules rules = RecallRules.of(task);

        assertEquals(List.of(CallHangStateEnum.EMPTY.getValue(), CallHangStateEnum.NO_ANSWER.getValue()),
                rules.results());
        assertEquals(2, rules.maxTimes());
        assertEquals(30, rules.minMinutes());
        // 间隔没到不取，到了就取
        assertFalse(rules.canRecall(CallHangStateEnum.NO_ANSWER.getValue(), 0, NOW.minusMinutes(29), NOW));
        assertTrue(rules.canRecall(CallHangStateEnum.NO_ANSWER.getValue(), 0, NOW.minusMinutes(30), NOW));
        // 次数用尽不再取：times=2，已拨 3 次（首拨 + 2 次重呼）才停
        assertFalse(rules.canRecall(CallHangStateEnum.NO_ANSWER.getValue(), 3, NOW.minusMinutes(999), NOW));
    }

    @Test
    void disabledWhenTaskDoesNotRecall() {
        OutTaskDO task = new OutTaskDO();
        task.setIsReCall(Boolean.FALSE);
        task.setReCallStatus(List.of(CallHangStateEnum.EMPTY.getValue()));
        task.setReCallNum(3);

        assertFalse(RecallRules.of(task).enabled());
    }

    @Test
    void invalidPolicyFallsBackInsteadOfBreakingScheduling() {
        OutTaskDO task = legacyEnabledTask();
        task.setReCallPolicy("这不是JSON");

        RecallRules rules = RecallRules.of(task);

        assertTrue(rules.enabled());
        assertEquals(2, rules.maxTimes());
    }

    @Test
    void perResultThresholdsAreIndependent() {
        OutTaskDO task = legacyEnabledTask();
        task.setReCallPolicy(JSONUtil.toJsonStr(List.of(
                new ReCallRule(CallHangStateEnum.EMPTY.getValue(), 3, 15),
                new ReCallRule(CallHangStateEnum.BUSY.getValue(), 1, 60))));
        RecallRules rules = RecallRules.of(task);

        // 空号 3 次、忙线 1 次：各结果的次数上限独立生效（count 含首次，times 是最多再呼几次）
        assertTrue(rules.canRecall(CallHangStateEnum.EMPTY.getValue(), 1, NOW.minusMinutes(15), NOW));
        assertFalse(rules.canRecall(CallHangStateEnum.BUSY.getValue(), 2, NOW.minusMinutes(60), NOW));

        // 不在策略里的结果一律不重呼，正常挂断绝不能被重呼
        assertFalse(rules.canRecall(CallHangStateEnum.NORMALLY.getValue(), 0, NOW.minusMinutes(999), NOW));
    }

    @Test
    void unusableRulesAreSkipped() {
        OutTaskDO task = legacyEnabledTask();
        // times=0、result 不存在、minutes 超上限，这三条都不该进策略
        task.setReCallPolicy(JSONUtil.toJsonStr(List.of(
                new ReCallRule(CallHangStateEnum.EMPTY.getValue(), 0, 15),
                new ReCallRule(999999, 2, 15),
                new ReCallRule(CallHangStateEnum.BUSY.getValue(), 2, 5000),
                new ReCallRule(CallHangStateEnum.NO_ANSWER.getValue(), 2, 45))));

        RecallRules rules = RecallRules.of(task);

        assertEquals(List.of(CallHangStateEnum.NO_ANSWER.getValue()), rules.results());
        assertEquals(2, rules.maxTimes());
        assertEquals(45, rules.minMinutes());
    }

    @Test
    void lastCallTimeMissingStillRecalls() {
        OutTaskDO task = legacyEnabledTask();

        assertTrue(RecallRules.of(task)
                .canRecall(CallHangStateEnum.EMPTY.getValue(), 0, null, NOW));
    }

    /**
     * e1290394 的修复点回归：{@code times} 是「最多再呼几次」，{@code count} 含首次，
     * 所以配 1 次重呼时必须真的呼得出那一次，配 2 次时第 3 通才停。
     * 旧写法 {@code count >= times} 会让 times=1 一次都不呼，这里防回归。
     */
    @Test
    void singleRecallStillFiresOnce() {
        OutTaskDO once = new OutTaskDO();
        once.setId(2L);
        once.setIsReCall(Boolean.TRUE);
        once.setReCallStatus(List.of(CallHangStateEnum.EMPTY.getValue()));
        once.setReCallNum(1);
        once.setReCallMinutes(30);

        RecallRules rules = RecallRules.of(once);

        assertTrue(rules.canRecall(CallHangStateEnum.EMPTY.getValue(), 1, NOW.minusMinutes(31), NOW));
        assertFalse(rules.canRecall(CallHangStateEnum.EMPTY.getValue(), 2, NOW.minusMinutes(999), NOW));
        // 首拨后间隔未到仍不呼
        assertFalse(rules.canRecall(CallHangStateEnum.EMPTY.getValue(), 1, NOW.minusMinutes(29), NOW));
    }

    private static OutTaskDO legacyEnabledTask() {
        OutTaskDO task = new OutTaskDO();
        task.setId(1L);
        task.setIsReCall(Boolean.TRUE);
        task.setReCallStatus(List.of(CallHangStateEnum.EMPTY.getValue(),
                CallHangStateEnum.NO_ANSWER.getValue()));
        task.setReCallNum(2);
        task.setReCallMinutes(30);
        return task;
    }
}
