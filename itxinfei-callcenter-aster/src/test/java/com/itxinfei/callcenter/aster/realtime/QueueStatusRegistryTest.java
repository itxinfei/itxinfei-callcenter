package com.itxinfei.callcenter.aster.realtime;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 队列实时登记表：逐轮累积 + Complete 原子替换的语义。
 */
class QueueStatusRegistryTest {

    @Test
    void 未采集时不冒充() {
        QueueStatusRegistry registry = new QueueStatusRegistry();
        QueueStatusRegistry.Snapshot snapshot = registry.snapshot();
        assertFalse(snapshot.collected());
        assertTrue(snapshot.rows().isEmpty());
        assertEquals(0, snapshot.totalWaiting());
        assertEquals(0, snapshot.longestWaitSeconds());
    }

    @Test
    void 一轮采集后可读() {
        QueueStatusRegistry registry = new QueueStatusRegistry();
        registry.update("800", 3, 90);
        registry.update("801", 1, 40);
        registry.complete();

        QueueStatusRegistry.Snapshot snapshot = registry.snapshot();
        assertTrue(snapshot.collected());
        assertEquals(3, snapshot.rows().get("800").getWaiting());
        assertEquals(90, snapshot.rows().get("800").getLongestWaitSeconds());
        assertEquals(4, snapshot.totalWaiting());
        assertEquals(90, snapshot.longestWaitSeconds());
    }

    @Test
    void 下一轮只保留新值() {
        QueueStatusRegistry registry = new QueueStatusRegistry();
        registry.update("800", 3, 90);
        registry.complete();
        // 第二轮只有 801，800 无事件——不该把上一轮的 800 留在快照里
        registry.update("801", 1, 40);
        registry.complete();

        QueueStatusRegistry.Snapshot snapshot = registry.snapshot();
        assertEquals(1, snapshot.rows().size());
        assertFalse(snapshot.rows().containsKey("800"));
        assertEquals(1, snapshot.totalWaiting());
    }

    @Test
    void 空队列名和非法数值被忽略或归零() {
        QueueStatusRegistry registry = new QueueStatusRegistry();
        registry.update(null, 5, 5);
        registry.update("  ", 5, 5);
        registry.update("800", null, -5);
        registry.complete();

        QueueStatusRegistry.QueueStat stat = registry.snapshot().rows().get("800");
        assertEquals(0, stat.getWaiting());
        assertEquals(0, stat.getLongestWaitSeconds());
        assertFalse(registry.snapshot().rows().containsKey(""));
    }
}
