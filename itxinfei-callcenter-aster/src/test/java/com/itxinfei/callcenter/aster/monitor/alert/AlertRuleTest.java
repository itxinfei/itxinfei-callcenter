package com.itxinfei.callcenter.aster.monitor.alert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 阈值方向口径：容量类「达到即异常」，连通类「低于即异常」。
 *
 * @author itxinfei（心飞为你飞）
 */
class AlertRuleTest {

    @Test
    void capacityMetricBreachesOnReach() {
        assertTrue(AlertRule.breached(85D, 85D, false), "等于阈值即命中");
        assertTrue(AlertRule.breached(90D, 85D, false));
        assertFalse(AlertRule.breached(84.9D, 85D, false));
    }

    @Test
    void connectivityMetricBreachesOnDropBelow() {
        assertTrue(AlertRule.breached(0D, 1D, true), "断开（0<1）命中");
        assertFalse(AlertRule.breached(1D, 1D, true), "刚好等于阈值不算断");
    }

    @Test
    void sampleDelegatesToRule() {
        AlertMetric.Sample disk = new AlertMetric.Sample(
                AlertMetric.DISK_USAGE, 90D, 85D, false, "");
        AlertMetric.Sample ami = new AlertMetric.Sample(
                AlertMetric.AMI_CONNECTED, 0D, 1D, true, "state=DISCONNECTED");

        assertTrue(disk.breached());
        assertTrue(ami.breached());
    }
}
