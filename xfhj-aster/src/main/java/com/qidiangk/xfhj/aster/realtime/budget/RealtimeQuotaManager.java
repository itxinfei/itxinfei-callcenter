package com.qidiangk.xfhj.aster.realtime.budget;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 实时对话通话时长额度守卫（进程内，按智能体 + 自然日统计）
 * <br/>
 * 厂商侧对实时语音 API 没有"总额度封顶"开关，免费额度 / 后付费都是一路烧下去，
 * 所以硬止损只能放在自己代码里。本类只做一件事：<b>记今天已经用掉多少秒</b>，
 * 由 {@link com.qidiangk.xfhj.aster.realtime.RealtimeCallSession} 在通话中按秒上报，
 * 由 {@code ProcessServiceImpl#realtime} 在接听前判定是否还能接。
 *
 * <h2>为什么按"秒"而不是按"token"</h2>
 * token 用量由厂商服务端计算，接听前拿不到；时长是本地可精确观测的量，
 * 且 token 与时长近似线性（同一通电话里采样率、编码固定），用时长做闸门最稳、零延迟。
 * 需要换算成本时用 {@link #estimateTokens(long)} 做粗估（见其注释）。
 *
 * <h2>并发与生命周期</h2>
 * 单例 Bean，通话线程（媒体线程上报、AGI 线程判定）与巡检线程都会读，
 * 内部全部走 {@link ConcurrentHashMap} + 原子量，不做阻塞。
 * 计数只保留在内存，重启归零 —— 这是刻意的：硬止损保的是"今天别烧穿"，
 * 重启丢失一两个自然日的累计，比引入一张高频写入的表更划算。
 *
 * @author mr.g
 */
@Slf4j
@Component
public class RealtimeQuotaManager {

    /** 无额度配置时的单日上限（秒）：30 分钟，够跑完一轮真实联调，又拦住"忘记挂机"的漏损 */
    public static final long DEFAULT_MAX_DAILY_SECONDS = 1800L;

    /** 预警阈值（用量占上限的比例）：到 80% 打一条 WARN，给运维留出反应时间 */
    private static final double WARN_RATIO = 0.8D;

    /** 每个智能体一份计数器（key 为 agentId） */
    private final Map<Long, Counter> counters = new ConcurrentHashMap<>();

    /**
     * 今日已用秒数
     *
     * @param agentId 智能体ID，null 归入 0 号桶
     * @return 今日累计通话秒数（含未结束的当前通话已上报部分）
     */
    public long usedToday(Long agentId) {
        Counter c = counter(agentId);
        c.rollIfNewDay();
        return c.seconds.get();
    }

    /**
     * 上报本通电话消耗的时长（同一通电话只应在结束时上报一次，重复上报会虚增）
     *
     * @param agentId  智能体ID
     * @param seconds  本通电话时长（秒），≤0 直接忽略
     */
    public void addSeconds(Long agentId, long seconds) {
        if (seconds <= 0) {
            return;
        }
        Counter c = counter(agentId);
        c.rollIfNewDay();
        long total = c.seconds.addAndGet(seconds);
        log.info("[Quota] 通话结束上报 {}s, agent={}, 今日累计 {}s", seconds, agentId, total);
    }

    /**
     * 今日额度是否已耗尽（接听前判定用）
     *
     * @param agentId          智能体ID
     * @param maxDailySeconds  单日上限（秒），≤0 表示不限
     * @return true 表示不应再接听新通话
     */
    public boolean isExhausted(Long agentId, long maxDailySeconds) {
        if (maxDailySeconds <= 0) {
            return false;
        }
        long used = usedToday(agentId);
        if (used >= maxDailySeconds) {
            log.warn("[Quota] 今日额度已耗尽, agent={}, used={}s, max={}s", agentId, used, maxDailySeconds);
            return true;
        }
        Counter c = counter(agentId);
        if (c.rollIfNewDay()) {
            return false;
        }
        if (!c.warned.get() && used >= maxDailySeconds * WARN_RATIO) {
            c.warned.set(true);
            log.warn("[Quota] 今日额度已用 {}s / {}s, agent={}，注意控量", used, maxDailySeconds, agentId);
        }
        return false;
    }

    /**
     * 今日剩余秒数（无限额返回 {@link Long#MAX_VALUE}，便于调用方直接比较）
     */
    public long remainingSeconds(Long agentId, long maxDailySeconds) {
        if (maxDailySeconds <= 0) {
            return Long.MAX_VALUE;
        }
        return Math.max(0L, maxDailySeconds - usedToday(agentId));
    }

    /**
     * 粗估 token 消耗（仅用于日志/成本展示，<b>不作为闸门</b>）
     * <br/>
     * 豆包实时语音按音频 token 计费，1 秒通话的输入 + 输出音频 token 量随服务端编码而定，
     * 这里取业界实时语音的常见量级 25 token/秒 做量级估算，误差可能数倍，勿用于对账。
     *
     * @param seconds 通话秒数
     * @return 估算 token 数
     */
    public long estimateTokens(long seconds) {
        return Math.max(0L, seconds) * 25L;
    }

    /** 清空全部计数（仅供单测与运维手工复位） */
    public void resetAll() {
        counters.clear();
    }

    private Counter counter(Long agentId) {
        return counters.computeIfAbsent(agentId == null ? 0L : agentId, k -> new Counter());
    }

    /** 单智能体的当日计数桶 */
    private static final class Counter {
        /** 当日已用秒数 */
        private final AtomicLong seconds = new AtomicLong();
        /** 计数所属自然日（过期即清零） */
        private volatile LocalDate date = LocalDate.now();
        /** 本日 80% 预警是否已打过 */
        private final AtomicBoolean warned = new AtomicBoolean(false);

        /**
         * 跨自然日清零
         *
         * @return true 表示本次调用发生了清零（调用方可据此忽略预警判定）
         */
        private boolean rollIfNewDay() {
            LocalDate today = LocalDate.now();
            if (today.equals(date)) {
                return false;
            }
            synchronized (this) {
                if (today.equals(date)) {
                    return false;
                }
                seconds.set(0L);
                warned.set(false);
                date = today;
                return true;
            }
        }
    }
}
