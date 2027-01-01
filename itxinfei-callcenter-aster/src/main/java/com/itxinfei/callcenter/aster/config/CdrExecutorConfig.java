package com.itxinfei.callcenter.aster.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 通话记录落库专用线程池。
 *
 * <p>点击外呼链路的 call_info 落库由 {@code CallControlServiceImpl#emit} 触发，而 emit 运行在
 * AMI 事件派发线程上（AsteriskJava 的连接事件分发是单线程）。同步落库会让一次 DB 写入阻塞
 * 后续所有 AMI 事件，表现为通道状态延迟、事件积压。这里把落库挪到独立线程。</p>
 *
 * <p>为什么是单线程：同一 callId 的事件必须按 begin→answer→finish 顺序处理，
 * 多线程并发消费会让迟到的 ANSWERED 覆盖已收尾的 HANG。单线程 FIFO 天然保序。</p>
 *
 * <p>队列有上限，满时退回调用线程执行（CallerRunsPolicy）：宁可让 AMI 线程慢一下，也不静默丢记录。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Configuration
public class CdrExecutorConfig {

    /** 通话记录落库线程池：单线程保序，队列容量按突发话务量给 */
    @Bean(name = "cdrExecutor")
    public ThreadPoolTaskExecutor cdrExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("cdr-persist-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("[Cdr] 落库线程池已初始化==>>prefix=cdr-persist-, core=1, max=1, queue=1000");
        return executor;
    }
}
