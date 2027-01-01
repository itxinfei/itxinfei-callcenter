package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AMI 连接健康检查配置。
 *
 * <p>为什么需要它：{@code AmiConfig} 只在启动时 {@code login()} 一次，断连后全仓 AMI 能力
 * （队列状态采集、通道挂断、坐席状态同步等）静默失效——9 处 {@code getState() != CONNECTED}
 * 都是直接跳过，没有任何自愈与告警。这里把「探活 + 重连」做成可开关的定时任务，
 * 默认开启，间隔 30 秒；多实例部署由 ShedLock 保证同一时刻只有一个实例执行。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.monitor.ami-health")
public class CallcenterAmiHealthProperties {

    /**
     * 是否开启 AMI 健康检查与自动重连，默认 true
     */
    private boolean enabled = true;

    /**
     * 探活间隔（毫秒），默认 30 秒
     */
    private long checkIntervalMs = 30000L;

    /**
     * 启动后首次探活延迟（毫秒），默认 60 秒（避开启动期 AMI 登录窗口）
     */
    private long initialDelayMs = 60000L;

}
