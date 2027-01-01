package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 通道看门狗配置。
 *
 * <p>回收两类悬挂通道：①通话存活超过 {@code max-lifetime-minutes}（转接/会议残留、事件丢失后无人挂）；
 * ②振铃后 {@code unanswered-timeout-seconds} 仍未接通（外呼久不接、呼入无人接听）。
 * 全部阈值可配，误杀面由 {@code batch-limit} 限制在单次扫描内。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.watchdog")
public class CallcenterWatchdogProperties {

    /**
     * 扫描间隔（毫秒），默认 60 秒
     */
    private long checkIntervalMs = 60000L;

    /**
     * 启动后首次扫描延迟（毫秒），默认 120 秒（避开启动期事件风暴）
     */
    private long initialDelayMs = 120000L;

    /**
     * 单通道最长存活分钟数，超过即挂断，默认 240（4 小时）
     */
    private int maxLifetimeMinutes = 240;

    /**
     * 振铃未接通多少秒后回收，默认 120
     */
    private int unansweredTimeoutSeconds = 120;

    /**
     * 单次扫描最多回收多少路，防止 Asterisk 异常时一次性挂掉大片，默认 20
     */
    private int batchLimit = 20;

}
