package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 外呼发起前守卫配置（M3 docs/74 §一）。
 * <p>开关默认全开；限流用进程内固定窗口，单实例口径（多实例部署需换 Redisson RRatelimiter，见 FixedWindowRateLimiter 注释）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.outbound-guard")
public class OutboundGuardProperties {

    /** 总开关：关掉后外呼不做任何前置校验（应急逃生口） */
    private boolean enabled = true;

    /** 禁呼时段开关 */
    private boolean quietPeriodEnabled = true;

    /** 预算停呼开关：关掉后即使预算耗尽也不拦（应急逃生口） */
    private boolean budgetStopEnabled = true;

    /** 建连限流开关 */
    private boolean rateLimitEnabled = true;

    /** 每分钟最大发起次数，默认 60（≈1 路并发节奏） */
    private int maxCallsPerMinute = 60;
}
