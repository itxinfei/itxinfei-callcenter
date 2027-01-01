package com.itxinfei.callcenter.aster.internal.agi.fastagi;

import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.internal.executor.AudioChainExecutors;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * AGI 挂机兜底巡检器。
 * <br />
 * 背景：原先每个在途呼叫都在 {@code service()} 里往媒体池提交一个
 * {@code while (!挂断) { sleep(5s); }} 的长驻轮询任务，一通呼叫长期占一个线程。
 * 媒体池（core 8 / max 32 / queue 64）很快被占满，队列满了以后
 * {@link java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy} 把这个死循环
 * 退回给提交方执行——而提交方正是 asterisk-java 的 AGI 协议线程。
 * <p>
 * 实测后果：200 并发呼入压测时 105 条通道全部停在 {@code Application: AGI} 状态，
 * 后端 AGI 线程全部阻塞在 {@code AgiAbstractScript.service} 第 61 行的 sleep 上，
 * 连 handler 的入口日志都打不出来；期间发起的外呼要约 3 分 15 秒后才被处理。
 * <p>
 * 现在改为一个共享扫描线程，每 {@link #SCAN_INTERVAL_MS} 毫秒巡检一次在途呼叫：
 * {@link AgiSupport#isHangup()} 只是查内存集合，开销可忽略，几百通并发也能扫完；
 * 检出挂断后交给 {@link AudioChainExecutors#executeTask} 收尾（收尾里有 0.5 秒清理等待，
 * 属短任务，不会压住扫描线程）。
 * <p>
 * 主路径仍是 AMI 挂机事件（毫秒级），本巡检器只在事件丢失时兜底。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public final class AgiHangupFallbackWatcher {

    /** 巡检间隔（毫秒）：与原来的兜底轮询间隔保持一致 */
    private static final long SCAN_INTERVAL_MS = 5000L;

    /** 在途呼叫：key=通道 UniqueID */
    private static final Map<String, Watched> WATCHED = new ConcurrentHashMap<>();

    /** 单线程足够：每轮只做内存判断，挂断收尾已转到任务池 */
    private static final ScheduledExecutorService SCANNER =
            Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "agi-hangup-watcher");
                thread.setDaemon(true);
                return thread;
            });

    static {
        SCANNER.scheduleWithFixedDelay(AgiHangupFallbackWatcher::scan,
                SCAN_INTERVAL_MS, SCAN_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private AgiHangupFallbackWatcher() {
    }

    /**
     * 登记一个在途呼叫，由巡检器负责在挂机事件丢失时兜底触发挂断处理
     *
     * @param uniqueId 通道 UniqueID
     * @param support  AGI 支持对象（用于判断是否已挂断）
     * @param onHangup 挂断处理（幂等由调用方的 AtomicBoolean 保证）
     */
    public static void watch(String uniqueId, AgiSupport support, Runnable onHangup) {
        if (uniqueId == null || support == null || onHangup == null) {
            return;
        }
        WATCHED.put(uniqueId, new Watched(support, onHangup));
    }

    /**
     * 注销巡检（挂断处理被触发后必须调用，否则每轮都会重复命中同一通）
     */
    public static void unwatch(String uniqueId) {
        if (uniqueId != null) {
            WATCHED.remove(uniqueId);
        }
    }

    /** 当前在途巡检数量（排查/测试用） */
    public static int watching() {
        return WATCHED.size();
    }

    private static void scan() {
        if (WATCHED.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Watched> entry : WATCHED.entrySet()) {
            try {
                if (!entry.getValue().support().isHangup()) {
                    continue;
                }
                // 先注销再收尾：收尾任务要等 0.5 秒清理，期间不应被下一轮重复命中
                if (WATCHED.remove(entry.getKey()) != null) {
                    AudioChainExecutors.executeTask(entry.getValue().onHangup());
                }
            } catch (Exception e) {
                // 单通异常不能拖垮整轮巡检，否则所有呼叫的兜底一起失效
                WATCHED.remove(entry.getKey());
                log.warn("挂机兜底巡检异常，已放弃该通道：uniqueId={}", entry.getKey(), e);
            }
        }
    }

    /** 巡检项 */
    private record Watched(AgiSupport support, Runnable onHangup) {
    }
}
