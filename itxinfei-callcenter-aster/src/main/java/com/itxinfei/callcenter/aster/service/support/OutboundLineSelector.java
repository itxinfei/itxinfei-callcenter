package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;

/**
 * 外呼线路选择：在池里按游标环形找一条还有并发余量的线路。
 *
 * <p>纯函数、不碰 Redis 和数据库，方便把「跳过满载线路」「上限为空视为不限」
 * 这类容易写错的规则钉在测试里。调度器负责提供游标和实时占用快照。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class OutboundLineSelector {

    public record LineOption(String lineId, Integer maxConcurrent) {
    }

    private OutboundLineSelector() {
    }

    /**
     * 从游标位置开始环形扫描，返回第一条未达到并发上限的线路下标。
     *
     * @param lines  线路池（顺序固定，通常按保存时的配置顺序）
     * @param busy   线路当前在跑数，key=lineId；<b>会被修改</b>：选中即 +1，让调用方
     *               在本地快照上继续扣减，不用每选一条就查一次库
     * @param cursor 轮转游标（Redis 自增值），只决定起点
     * @return 选中下标；池内全部满载或不可用返回 -1
     */
    public static int choose(List<LineOption> lines, Map<String, Integer> busy, long cursor) {
        if (lines == null || lines.isEmpty()) {
            return -1;
        }
        int size = lines.size();
        long start = Math.floorMod(cursor, size);
        for (int step = 0; step < size; step++) {
            int index = (int) ((start + step) % size);
            LineOption line = lines.get(index);
            if (line == null || Fc.isBlank(line.lineId())) {
                continue;
            }
            int limit = line.maxConcurrent() == null ? Integer.MAX_VALUE : line.maxConcurrent();
            if (limit <= 0) {
                continue;
            }
            int used = busy.getOrDefault(line.lineId(), 0);
            if (used < limit) {
                busy.merge(line.lineId(), 1, Integer::sum);
                return index;
            }
        }
        return -1;
    }
}
