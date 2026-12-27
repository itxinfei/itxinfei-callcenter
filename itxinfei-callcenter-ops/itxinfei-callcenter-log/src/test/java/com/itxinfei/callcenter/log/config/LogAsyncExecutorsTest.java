package com.itxinfei.callcenter.log.config;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LogAsyncExecutors} 行为契约：任务在池线程执行；队列满时退回调用线程（不丢任务）；
 * 池关闭后不再接收任务。
 * <p>对应 DEC-11 收口尾巴：log 模块不再使用 Hutool 无界池，池必须有明确上限与背压口径。</p>
 */
class LogAsyncExecutorsTest {

    /** 与 {@link LogAsyncExecutors} 的池参数保持一致（core 2 / max 4 / queue 50） */
    private static final int CORE = 2;
    private static final int MAX = 4;
    private static final int QUEUE = 50;

    @Test
    void poolIsBoundedAndKeepsTasksOnOverload() throws InterruptedException {
        // 1) 池线程确实执行任务，且不在调用线程
        int tasks = 5;
        CountDownLatch done = new CountDownLatch(tasks);
        AtomicInteger counter = new AtomicInteger();
        AtomicReference<String> workerThread = new AtomicReference<>();
        for (int i = 0; i < tasks; i++) {
            LogAsyncExecutors.execute(() -> {
                workerThread.set(Thread.currentThread().getName());
                counter.incrementAndGet();
                done.countDown();
            });
        }
        assertTrue(done.await(10, TimeUnit.SECONDS), "池任务未在超时内全部完成");
        assertEquals(tasks, counter.get());
        assertTrue(workerThread.get().startsWith("log-async-task-"),
                "任务应在池线程执行，实际线程=" + workerThread.get());

        // 2) 占满线程与队列后，再来任务应由调用线程兜底（CallerRunsPolicy，不丢任务）
        CountDownLatch coreStarted = new CountDownLatch(CORE);
        CountDownLatch gate = new CountDownLatch(1);
        Runnable blocking = () -> {
            coreStarted.countDown();
            try {
                gate.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };
        for (int i = 0; i < CORE; i++) {
            LogAsyncExecutors.execute(blocking);
        }
        assertTrue(coreStarted.await(10, TimeUnit.SECONDS), "core 线程未在超时内启动");

        // 队列填满（core 线程被 blocking 占住，这些任务不会被消费）
        for (int i = 0; i < QUEUE; i++) {
            LogAsyncExecutors.execute(() -> {
            });
        }
        // 再把线程从 core 扩到 max：队列已满，新任务走新建线程，同样阻塞在 gate
        for (int i = 0; i < MAX - CORE; i++) {
            LogAsyncExecutors.execute(blocking);
        }

        AtomicBoolean callerRan = new AtomicBoolean(false);
        LogAsyncExecutors.execute(() -> callerRan.set(true));
        assertTrue(callerRan.get(), "线程与队列都满时应退回调用线程执行（任务不能丢）");

        gate.countDown();
        LogAsyncExecutors.shutdown();

        // 3) 池关闭后不再接收任务（JDK CallerRunsPolicy 在 isShutdown 时丢弃，属预期）
        AtomicInteger afterShutdown = new AtomicInteger();
        LogAsyncExecutors.execute(afterShutdown::incrementAndGet);
        assertEquals(0, afterShutdown.get(), "池关闭后不应再执行新任务");
        assertFalse(Thread.currentThread().getName().startsWith("log-async-task-"));
    }
}
