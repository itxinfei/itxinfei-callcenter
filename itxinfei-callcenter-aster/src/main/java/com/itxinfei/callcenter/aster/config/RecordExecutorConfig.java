package com.itxinfei.callcenter.aster.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 录音链路专用线程池。
 *
 * <p>录音回写和等待录音 fileId 都是长阻塞任务：前者最多等 5 秒等占位记录落库，
 * 后者最多轮询 60 秒等 curl 上传把 fileId 写回。原来它们挤在 Spring 默认的
 * applicationTaskExecutor（8 线程）里，并发十几通同时挂机就能把池占满，
 * 连带其它业务异步任务一起排队。</p>
 *
 * <p>这里拆成两个池，各管一段，避免互相拖死：</p>
 * <ul>
 *   <li>{@code recordExecutor}：上传成功后的回写，短任务，队列留大一些；</li>
 *   <li>{@code recordWaitExecutor}：等待 fileId 的轮询，长任务，线程数按并发通话量给；</li>
 *   <li>{@code transcribeExecutor}：录音转写，耗时约等于音频时长，独立池避免拖住上面两个池。</li>
 * </ul>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Configuration
public class RecordExecutorConfig {

    /** 录音回写线程池 */
    @Bean(name = "recordExecutor")
    public ThreadPoolTaskExecutor recordExecutor() {
        return build(4, 16, 200, "record-writeback-", 60);
    }

    /** 等待录音 fileId 的线程池，线程数按并发通话量给，单任务最长占 60 秒 */
    @Bean(name = "recordWaitExecutor")
    public ThreadPoolTaskExecutor recordWaitExecutor() {
        return build(8, 64, 100, "record-wait-", 70);
    }

    /** 录音转写线程池，单任务时长≈音频时长（分钟级），队列满时退回调用线程执行，不丢任务 */
    @Bean(name = "transcribeExecutor")
    public ThreadPoolTaskExecutor transcribeExecutor() {
        return build(2, 8, 100, "transcribe-", 180);
    }

    private ThreadPoolTaskExecutor build(int core, int max, int queue, String prefix, int awaitSeconds) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(core);
        executor.setMaxPoolSize(max);
        executor.setQueueCapacity(queue);
        executor.setThreadNamePrefix(prefix);
        // 队列满了让调用线程自己跑：录音回写和消息落库宁可慢，也不能丢
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(awaitSeconds);
        executor.initialize();
        log.info("[Record] 线程池已初始化==>>prefix={}, core={}, max={}, queue={}", prefix, core, max, queue);
        return executor;
    }
}
