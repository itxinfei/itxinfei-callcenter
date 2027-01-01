package com.itxinfei.callcenter.aster.realtime;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 队列实时状态内存登记表。
 *
 * <p>数据来自 AMI {@code QueueStatus} 推送的 {@code QueueParams} 事件（每个队列当前排队数 calls、
 * 最长等待 holdTime），由 {@code QueueStatusCollector} 逐轮累积、{@code QueueStatusComplete} 收尾。
 * 进程内快照，不做持久化——它是「此刻」的看板数据，落库没有意义。</p>
 *
 * <p>为什么不在 complete 里直接覆盖：每轮先发 Params 再发 Complete，
 * 用临时表累积、Complete 时才原子替换，避免上一轮的队列残留在这一轮。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class QueueStatusRegistry {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 本轮累积（Params 事件逐条更新） */
    private final Map<String, QueueStat> current = new HashMap<>();
    /** 最近一轮完整快照 */
    private volatile Map<String, QueueStat> latest = Map.of();
    private volatile String generatedAt;
    /** 是否至少收齐过一轮：区分「没开启/没连上 Asterisk」和「开了但当前无人排队」 */
    private volatile boolean collected;

    /** 单个队列的实时状态 */
    @Data
    @AllArgsConstructor
    public static class QueueStat {
        private String queueName;
        /** 当前排队人数 */
        private int waiting;
        /** 最长等待秒数 */
        private int longestWaitSeconds;
    }

    /** 只读快照 */
    public record Snapshot(String generatedAt, boolean collected, Map<String, QueueStat> rows) {

        public int totalWaiting() {
            return rows.values().stream().mapToInt(QueueStat::getWaiting).sum();
        }

        public int longestWaitSeconds() {
            return rows.values().stream().mapToInt(QueueStat::getLongestWaitSeconds).max().orElse(0);
        }
    }

    /** 更新一条队列参数；参数为空的事件直接忽略，避免把上一轮的值冲掉 */
    public synchronized void update(String queueName, Integer calls, Integer holdTime) {
        if (queueName == null || queueName.isBlank()) {
            return;
        }
        current.put(queueName.trim(), new QueueStat(queueName.trim(),
                calls == null ? 0 : Math.max(0, calls),
                holdTime == null ? 0 : Math.max(0, holdTime)));
    }

    /** 一轮 QueueStatus 结束：原子替换快照并盖上生成时间 */
    public synchronized void complete() {
        latest = Map.copyOf(current);
        current.clear();
        collected = true;
        generatedAt = LocalDateTime.now().format(TIME_FORMAT);
    }

    public Snapshot snapshot() {
        return new Snapshot(generatedAt, collected, latest);
    }
}
