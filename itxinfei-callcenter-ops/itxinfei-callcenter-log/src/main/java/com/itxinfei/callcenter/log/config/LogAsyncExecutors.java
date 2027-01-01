package com.itxinfei.callcenter.log.config;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * log 模块专用有界线程池（DEC-11 收口尾巴）。
 * <br />
 * 背景：{@code cn.hutool.core.thread.ThreadUtil#execAsync} 底层是 Hutool 全局共享的
 * 「每任务一线程」缓存池（无上限），三方接口变慢或巡检堆积时会持续建线程直至 OOM。
 * §29 已把音频链路的无界池全部换成 {@code AudioChainExecutors}，当时 log 模块因不依赖 aster
 * 无法复用那个池，唯一一处遗留就是 {@code TaskServiceImpl} 的接口配置异步清理。
 * <p>
 * 这里独立建池而不是并入 Spring 默认任务执行器：Spring Boot 默认的
 * {@code applicationTaskExecutor} 最大线程数与队列都取 {@code Integer.MAX_VALUE}，本质同样无上限，
 * 换过去只是把无界换个名字；本池有明确上限，队列满时退回调用线程执行（{@link ThreadPoolExecutor.CallerRunsPolicy}），
 * 宁可让本轮巡检慢一下，也不静默丢任务。
 * <p>
 * 为什么是静态持有者而不是 Spring Bean：调用点语义与 aster 侧一致（一次性异步任务），
 * 且 log 模块可能被非 Spring 场景（测试、脚本）直接引用；线程全部 daemon，JVM 退出不受阻；
 * {@link #shutdown()} 供容器关闭与测试收尾使用。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class LogAsyncExecutors {

    /**
     * 异步任务池：接口配置比对清理这类「偶发、秒级」的任务。
     * <p>core 2 / max 4 / queue 50 足够覆盖多 route 并发巡检；超出后退回调用线程，不丢任务。</p>
     */
    private static final ThreadPoolExecutor TASK = new ThreadPoolExecutor(
            2, 4, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(50),
            namedDaemon("log-async-task-"),
            new ThreadPoolExecutor.CallerRunsPolicy());

    private LogAsyncExecutors() {
    }

    /** 提交异步任务（等价于原先的 {@code ThreadUtil.execAsync}，但有界） */
    public static void execute(Runnable task) {
        TASK.execute(task);
    }

    /**
     * 停止接收新任务并中断在途任务（容器关闭 / 测试收尾用）。
     * <p>不等待在途任务完成：任务均为 DB 比对删除这类可重入的短操作，下次巡检会重做。</p>
     */
    public static void shutdown() {
        TASK.shutdownNow();
    }

    /** 生成带名字、daemon 的线程工厂，便于排查时区分池来源 */
    private static ThreadFactory namedDaemon(String prefix) {
        AtomicInteger seq = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + seq.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
