package com.itxinfei.callcenter.aster.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.asteriskjava.manager.action.QueueStatusAction;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 定时向 Asterisk 发 {@code QueueStatus}，换取队列实时参数事件。
 *
 * <p>为什么用轮询而不是订阅：Asterisk 的 {@code QueueStatus} 是「发一次 Action 推一轮」的请求式接口，
 * 没有常驻推送；要持续刷新只能定时发。默认开启——大屏/监控要直接看到「此刻排队」，
 * 连接未就绪时静默跳过，不会向 Asterisk 发出任何请求。</p>
 *
 * <p>开关打开后按固定间隔轮询；连接未就绪时静默跳过，不发无关错误日志。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueueStatusPoller {

    /** 等 Asterisk 回执的超时；回执本身很快，超时只是兜底 */
    private static final long ACTION_TIMEOUT_MS = 3000L;

    private final ObjectProvider<ManagerConnection> connectionProvider;

    @Value("${itxinfei-callcenter.monitor.queue-status.enabled:false}")
    private boolean enabled;

    /** 累计采集轮次（开启后计） */
    private final AtomicLong pollAttempts = new AtomicLong();
    /** 累计采集失败（连接在但 sendAction 抛错） */
    private final AtomicLong pollFailures = new AtomicLong();
    /** 最近一次成功采集时间；供告警判断「采集是否还在工作」 */
    private volatile LocalDateTime lastSuccessAt;

    public long getPollAttempts() {
        return pollAttempts.get();
    }

    public long getPollFailures() {
        return pollFailures.get();
    }

    public LocalDateTime getLastSuccessAt() {
        return lastSuccessAt;
    }

    @Scheduled(fixedDelayString = "${itxinfei-callcenter.monitor.queue-status.interval-ms:10000}",
            initialDelayString = "${itxinfei-callcenter.monitor.queue-status.initial-ms:15000}")
    @SchedulerLock(name = "QueueStatusPoller#poll")
    public void poll() {
        if (!enabled) {
            return;
        }
        ManagerConnection connection = connectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            log.debug("[QueueStatus] AMI 未连接，跳过本轮队列状态采集");
            return;
        }
        pollAttempts.incrementAndGet();
        try {
            connection.sendAction(new QueueStatusAction(), ACTION_TIMEOUT_MS);
            lastSuccessAt = LocalDateTime.now();
        } catch (Exception e) {
            pollFailures.incrementAndGet();
            log.warn("[QueueStatus] 队列状态采集失败==>>err={}", e.getMessage());
        }
    }
}
