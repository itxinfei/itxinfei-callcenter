package com.itxinfei.callcenter.aster.monitor.alert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 告警状态机：首次越界即通知、持续异常按最小间隔重复、恢复即通知、正常不吭声。
 *
 * @author itxinfei（心飞为你飞）
 */
class AlertStateStoreTest {

    private static final long MIN_INTERVAL_MS = 300_000L;

    private final AlertStateStore store = new AlertStateStore();

    @Test
    void firstBreachNotifies() {
        AlertStateStore.Decision decision = store.evaluate(AlertMetric.DISK_USAGE, true, 1000L, MIN_INTERVAL_MS);

        assertTrue(decision.shouldNotify());
        assertFalse(decision.recovered());
        assertTrue(store.firing().contains(AlertMetric.DISK_USAGE));
    }

    @Test
    void sustainedBreachIsSilentUntilMinIntervalPassed() {
        store.evaluate(AlertMetric.DISK_USAGE, true, 1000L, MIN_INTERVAL_MS);

        assertFalse(store.evaluate(AlertMetric.DISK_USAGE, true, 200_000L, MIN_INTERVAL_MS).shouldNotify(),
                "未到最小间隔不该重复轰炸");
        assertTrue(store.evaluate(AlertMetric.DISK_USAGE, true, 400_000L, MIN_INTERVAL_MS).shouldNotify(),
                "超过最小间隔要再提醒一次，避免一直没人处理失声");
    }

    @Test
    void recoveryNotifiesOnceAndClearsState() {
        store.evaluate(AlertMetric.AMI_CONNECTED, true, 1000L, MIN_INTERVAL_MS);

        AlertStateStore.Decision recovered = store.evaluate(AlertMetric.AMI_CONNECTED, false, 2000L, MIN_INTERVAL_MS);

        assertTrue(recovered.shouldNotify());
        assertTrue(recovered.recovered());
        assertFalse(store.firing().contains(AlertMetric.AMI_CONNECTED), "恢复后应移出 firing");
    }

    @Test
    void healthyMetricNeverNotifies() {
        assertFalse(store.evaluate(AlertMetric.QUEUE_BACKLOG, false, 1000L, MIN_INTERVAL_MS).shouldNotify());
        assertTrue(store.firing().isEmpty());
    }

    @Test
    void repeatedRecoveryIsNotNotifiedTwice() {
        store.evaluate(AlertMetric.AGI_REACHABLE, true, 1000L, MIN_INTERVAL_MS);
        store.evaluate(AlertMetric.AGI_REACHABLE, false, 2000L, MIN_INTERVAL_MS);

        AlertStateStore.Decision again = store.evaluate(AlertMetric.AGI_REACHABLE, false, 3000L, MIN_INTERVAL_MS);

        assertFalse(again.shouldNotify(), "已恢复且已通知过，继续正常不该再发");
    }
}
