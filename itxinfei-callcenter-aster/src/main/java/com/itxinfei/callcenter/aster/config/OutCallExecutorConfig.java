package com.itxinfei.callcenter.aster.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 外呼专用线程池配置。
 * @author itxinfei（心飞为你飞）
 */
@Configuration
public class OutCallExecutorConfig {

    /**
     * 外呼任务主循环线程池 Bean 名称
     */
    public static final String OUT_TASK_EXECUTOR = "outTaskExecutor";

    /**
     * 外呼单通呼叫线程池 Bean 名称
     */
    public static final String OUT_CALL_EXECUTOR = "outCallExecutor";

    /**
     * TTS 预生成线程池名。
     */
    public static final String TTS_PREGEN_EXECUTOR = "ttsPregenExecutor";

    /**
     * 应用通用异步线程池。
     */
    /**
     * 通用异步池：兜底值必须显式有界（与 application.yml 的 8/32/200 对齐）。
     * 取 Integer.MAX_VALUE 时队列永不满、maxPoolSize 形同虚设，任务堆积会一直占内存直到 OOM。
     */
    @Primary
    @Bean("taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor(
            @Value("${spring.task.execution.pool.core-size:8}") int coreSize,
            @Value("${spring.task.execution.pool.max-size:32}") int maxSize,
            @Value("${spring.task.execution.pool.queue-capacity:200}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setThreadNamePrefix("task-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * 任务主循环线程池：每个运行中的外呼任务占用一个线程，直至任务跑完。
     */
    @Bean(OUT_TASK_EXECUTOR)
    public ThreadPoolTaskExecutor outTaskExecutor(
            @Value("${out-call.task.core-size:2}") int coreSize,
            @Value("${out-call.task.max-size:64}") int maxSize) {
        return buildExecutor("out-task-", coreSize, maxSize);
    }

    /**
     * 单通呼叫线程池：每个呼叫阻塞等待挂机（受 CallServiceImpl 硬超时约束），并发上限约等于所有任务的机器人并发之和。
     */
    @Bean(OUT_CALL_EXECUTOR)
    public ThreadPoolTaskExecutor outCallExecutor(
            @Value("${out-call.call.core-size:8}") int coreSize,
            @Value("${out-call.call.max-size:256}") int maxSize) {
        return buildExecutor("out-call-", coreSize, maxSize);
    }

    /**
     * TTS 预生成线程池：调用外部合成 API 属慢阻塞操作，与外呼链路隔离；
     * 队列满直接拒绝，任务留在库里由重启恢复逻辑接管。
     */
    @Bean(TTS_PREGEN_EXECUTOR)
    public ThreadPoolTaskExecutor ttsPregenExecutor(
            @Value("${tts.pregen.core-size:1}") int coreSize,
            @Value("${tts.pregen.max-size:2}") int maxSize) {
        return buildExecutor("tts-pregen-", coreSize, maxSize);
    }

    private ThreadPoolTaskExecutor buildExecutor(String threadNamePrefix, int coreSize, int maxSize) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        // 队列容量为 0 => 使用 SynchronousQueue，阻塞任务直接扩容到 maxPoolSize，避免在无界队列中被饿死
        executor.setQueueCapacity(0);
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setThreadNamePrefix(threadNamePrefix);
        // 池满时抛出 RejectedExecutionException，由调用方感知并释放锁/信号量后下一轮重试
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
