package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 预测拨号任务级开关的取值口径：显式配置优先，未配置才回落全局。
 *
 * @author itxinfei（心飞为你飞）
 */
class OutboundPacingSwitchTest {

    private static OutTaskDO task(Boolean pacingEnabled) {
        OutTaskDO task = new OutTaskDO();
        task.setPacingEnabled(pacingEnabled);
        return task;
    }

    @Test
    void taskOverrideWinsOverGlobal() {
        assertTrue(OutboundTaskScheduler.pacingEnabled(task(true), false));
        assertFalse(OutboundTaskScheduler.pacingEnabled(task(false), true));
    }

    @Test
    void unsetFallsBackToGlobal() {
        assertTrue(OutboundTaskScheduler.pacingEnabled(task(null), true));
        assertFalse(OutboundTaskScheduler.pacingEnabled(task(null), false));
    }
}
