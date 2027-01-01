package com.itxinfei.callcenter.aster.monitor.alert;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 告警状态机：NORMAL → FIRING（首次即通知）→ 持续异常按最小间隔重复提醒 → 恢复即通知。
 *
 * <p>为什么必须维护状态而不是「每次越界就发」：磁盘涨到 86% 后会长期停在 86%，
 * 每分钟一条会把群刷屏；但完全只发一次又会让「一直没人处理」失声，所以持续异常按
 * {@code min-interval-ms} 重复提醒。</p>
 *
 * <p>多实例部署下每个实例各有一份内存状态，可能出现同一指标被两个实例交替通知；
 * 采样本身有 ShedLock 串行化，实际只有抢到锁的实例会走到判定，重复概率极低。
 * 若后续上 Redis 共享状态，把 {@link #evaluate} 换成 Lua 即可。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class AlertStateStore {

    private enum Status {
        /** 正常 */
        NORMAL,
        /** 告警中 */
        FIRING
    }

    private static final class Entry {
        private Status status;
        private long lastNotifyAt;
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    /**
     * 一次判定的结果。组件名避开 {@code notify}——record 的访问器会与 {@link Object#notify()} 撞名。
     *
     * @param shouldNotify 是否需要发通知
     * @param recovered    true=这是一条「已恢复」通知
     */
    public record Decision(boolean shouldNotify, boolean recovered) {
    }

    /**
     * 根据当前是否越界推进状态并决定是否通知。
     *
     * @param metric        指标名
     * @param breached      本次采样是否命中阈值
     * @param nowMs         当前时间戳（毫秒），由调用方传入以便测试
     * @param minIntervalMs 持续异常时的最小提醒间隔（毫秒）
     */
    public synchronized Decision evaluate(String metric, boolean breached, long nowMs, long minIntervalMs) {
        Entry entry = entries.get(metric);
        if (breached) {
            if (entry == null || entry.status != Status.FIRING) {
                Entry firing = new Entry();
                firing.status = Status.FIRING;
                firing.lastNotifyAt = nowMs;
                entries.put(metric, firing);
                return new Decision(true, false);
            }
            if (nowMs - entry.lastNotifyAt >= minIntervalMs) {
                entry.lastNotifyAt = nowMs;
                return new Decision(true, false);
            }
            return new Decision(false, false);
        }
        if (entry != null && entry.status == Status.FIRING) {
            entries.remove(metric);
            return new Decision(true, true);
        }
        return new Decision(false, false);
    }

    /** 当前处于告警中的指标名，供排查接口/日志使用 */
    public Set<String> firing() {
        return Set.copyOf(entries.keySet());
    }
}
