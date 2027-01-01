package com.itxinfei.callcenter.aster.internal.ami;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.config.CallcenterAmiHealthProperties;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * AMI 连接健康检查：探活 + 断连自愈。
 *
 * <p>背景：{@link AmiConfig} 只在容器启动时登录一次，之后连接断开不会有人重连，
 * 全仓 9 处 {@code getState() != CONNECTED} 又都是静默跳过——结果就是「监控看着正常、
 * 实际所有 AMI 操作都没生效」。本类每 {@code check-interval-ms} 探一次：
 * 已连接只更新状态；未连接先 {@code logoff()} 再 {@code login()}，成功/失败都计数并留日志。</p>
 *
 * <p>为什么用 {@link ObjectProvider} 而不是直接注入：{@code ManagerConnection} 是
 * {@code @ConditionalOnMissingBean} 条件装配的，没有 Asterisk 配置的应用（如纯本地起 boot）
 * 可能根本没有这个 Bean，直接注入会导致启动失败。</p>
 *
 * <p>多实例部署靠 ShedLock 串行化，避免 N 个实例同时抢着重连把 AMI 打满。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AmiHealth {

    private final ObjectProvider<ManagerConnection> connectionProvider;
    private final CallcenterAmiHealthProperties properties;

    /** 累计探活次数 */
    private final AtomicLong checks = new AtomicLong();
    /** 累计发起重连次数（发现断连即计一次，不论成功与否） */
    private final AtomicLong reconnectAttempts = new AtomicLong();
    /** 累计重连成功次数 */
    private final AtomicLong reconnectSuccesses = new AtomicLong();

    /** 最近一次探活看到的连接状态，供告警指标读取 */
    private volatile ManagerConnectionState lastState;
    /** 最近一次探活时间 */
    private volatile LocalDateTime lastCheckAt;

    /**
     * 当前 AMI 连接状态；没有连接 Bean 时返回 {@link ManagerConnectionState#DISCONNECTED}。
     */
    public ManagerConnectionState currentState() {
        ManagerConnection connection = connectionProvider.getIfAvailable();
        return connection == null ? ManagerConnectionState.DISCONNECTED : connection.getState();
    }

    public long getChecks() {
        return checks.get();
    }

    public long getReconnectAttempts() {
        return reconnectAttempts.get();
    }

    public long getReconnectSuccesses() {
        return reconnectSuccesses.get();
    }

    public ManagerConnectionState getLastState() {
        return lastState;
    }

    public LocalDateTime getLastCheckAt() {
        return lastCheckAt;
    }

    @Scheduled(fixedDelayString = "${itxinfei-callcenter.monitor.ami-health.check-interval-ms:30000}",
            initialDelayString = "${itxinfei-callcenter.monitor.ami-health.initial-delay-ms:60000}")
    @SchedulerLock(name = "AmiHealth#check")
    public void check() {
        if (!properties.isEnabled()) {
            return;
        }
        ManagerConnection connection = connectionProvider.getIfAvailable();
        if (connection == null) {
            lastState = ManagerConnectionState.DISCONNECTED;
            lastCheckAt = LocalDateTime.now();
            return;
        }
        checks.incrementAndGet();
        lastCheckAt = LocalDateTime.now();
        ManagerConnectionState state = connection.getState();
        lastState = state;
        if (state == ManagerConnectionState.CONNECTED) {
            return;
        }
        reconnectAttempts.incrementAndGet();
        log.warn("[AMI健康] 连接未就绪 state={}，尝试重连", state);
        try {
            // 先登出清掉半死连接的状态机，再重新登录；logoff 抛异常也不能阻断 login
            try {
                connection.logoff();
            } catch (Exception ignored) {
                log.debug("[AMI健康] 重连前 logoff 异常（可忽略）==>>{}", ignored.getMessage());
            }
            connection.login();
            lastState = connection.getState();
            if (lastState == ManagerConnectionState.CONNECTED) {
                reconnectSuccesses.incrementAndGet();
                log.info("[AMI健康] 重连成功");
            } else {
                log.error("[AMI健康] 重连后仍未连接 state={}", lastState);
            }
        } catch (Exception e) {
            log.error("[AMI健康] 重连失败==>>{}", e.getMessage(), e);
        }
    }
}
