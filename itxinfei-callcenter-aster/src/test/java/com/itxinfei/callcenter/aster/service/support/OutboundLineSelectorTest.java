package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.service.support.OutboundLineSelector.LineOption;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 线路并发配比：轮转起点、跳过满载线路、上限为空视为不限。
 *
 * <p>调度器每次取线都会递增游标（保证不限线路也均匀分流），
 * 这里按「连续取线」的调用方式钉住选择结果。</p>
 */
class OutboundLineSelectorTest {

    private static List<LineOption> unlimitedPool() {
        return List.of(new LineOption("trunk_a", null),
                new LineOption("trunk_b", null),
                new LineOption("trunk_c", null));
    }

    @Test
    void startsFromCursorAndRotates() {
        List<LineOption> lines = unlimitedPool();
        Map<String, Integer> busy = new HashMap<>();

        assertEquals(0, OutboundLineSelector.choose(lines, busy, 0));
        assertEquals(1, OutboundLineSelector.choose(lines, busy, 1));
        assertEquals(2, OutboundLineSelector.choose(lines, busy, 2));
        // 游标绕回起点
        assertEquals(0, OutboundLineSelector.choose(lines, busy, 3));
    }

    @Test
    void skipsFullLineAndKeepsCursorOrder() {
        // a 限 1 路且已占满；b/c 不限
        List<LineOption> lines = List.of(
                new LineOption("trunk_a", 1),
                new LineOption("trunk_b", null),
                new LineOption("trunk_c", null));
        Map<String, Integer> busy = new HashMap<>(Map.of("trunk_a", 1));

        // 从 a 起：a 满 → b
        assertEquals(1, OutboundLineSelector.choose(lines, busy, 0));
        // 选中线路在快照里被扣减，下一轮游标推进后仍按顺序走
        assertEquals(1, busy.get("trunk_b"));
        assertEquals(2, OutboundLineSelector.choose(lines, busy, 2));
        assertEquals(1, OutboundLineSelector.choose(lines, busy, 3));
    }

    @Test
    void returnsMinusOneWhenAllFull() {
        List<LineOption> lines = List.of(
                new LineOption("trunk_a", 1),
                new LineOption("trunk_b", 1),
                new LineOption("trunk_c", 1));
        Map<String, Integer> busy = new HashMap<>(Map.of(
                "trunk_a", 1, "trunk_b", 1, "trunk_c", 1));

        assertEquals(-1, OutboundLineSelector.choose(lines, busy, 0));
    }

    /** 只配了一条不限线路时，无论游标怎么变都只有它可选 */
    @Test
    void singleUnlimitedLineAlwaysSelectable() {
        List<LineOption> lines = List.of(new LineOption("trunk_a", null));
        Map<String, Integer> busy = new HashMap<>();

        assertEquals(0, OutboundLineSelector.choose(lines, busy, 0));
        assertEquals(0, OutboundLineSelector.choose(lines, busy, 999));
    }

    @Test
    void negativeCursorIsNormalized() {
        List<LineOption> lines = unlimitedPool();
        Map<String, Integer> busy = new HashMap<>();

        assertEquals(2, OutboundLineSelector.choose(lines, busy, -1));
    }

    @Test
    void zeroLimitIsNotSelectable() {
        List<LineOption> lines = List.of(
                new LineOption("trunk_a", 0),
                new LineOption("trunk_b", null));
        Map<String, Integer> busy = new HashMap<>();

        int index = OutboundLineSelector.choose(lines, busy, 0);
        assertEquals(1, index);
        assertTrue(busy.containsKey("trunk_b"));
    }
}
