package com.itxinfei.callcenter.aster.service.support;

/**
 * 计费时长与金额计算（B1 成本口径，纯函数）。
 *
 * <p>规则按 docs/74 §3.1 定稿，数值存库不硬编码：
 * <ul>
 *   <li>起收：实际通话秒数不足 {@code minSeconds} 按 {@code minSeconds} 计；</li>
 *   <li>取整：按 {@code roundSeconds} 向上取整到其倍数；</li>
 *   <li>金额 = 接通费 + ⌈计费分钟⌉ × 每分钟费率，单位「分」。</li>
 * </ul>
 * 默认 6 秒起收、60 秒向上取整（Q9）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class BillingDurationCalculator {

    /** 默认起收秒数 */
    public static final int DEFAULT_MIN_SECONDS = 6;
    /** 默认取整秒数 */
    public static final int DEFAULT_ROUND_SECONDS = 60;
    /** 每分钟秒数 */
    private static final int SECONDS_PER_MINUTE = 60;

    private final int minSeconds;
    private final int roundSeconds;

    public BillingDurationCalculator() {
        this(DEFAULT_MIN_SECONDS, DEFAULT_ROUND_SECONDS);
    }

    public BillingDurationCalculator(int minSeconds, int roundSeconds) {
        if (minSeconds < 0) {
            throw new IllegalArgumentException("起收秒数不能为负：" + minSeconds);
        }
        if (roundSeconds <= 0) {
            throw new IllegalArgumentException("取整秒数必须为正：" + roundSeconds);
        }
        this.minSeconds = minSeconds;
        this.roundSeconds = roundSeconds;
    }

    /**
     * 计费秒数：{@code raw <= 0} 记 0；否则取「起收值」与「向上取整值」的较大者。
     */
    public long billableSeconds(long rawSeconds) {
        if (rawSeconds <= 0) {
            return 0L;
        }
        long rounded = ((rawSeconds + roundSeconds - 1) / roundSeconds) * roundSeconds;
        return Math.max(minSeconds, rounded);
    }

    /**
     * 计费分钟数：计费秒数按分钟向上取整。
     */
    public long billableMinutes(long rawSeconds) {
        long seconds = billableSeconds(rawSeconds);
        return (seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE;
    }

    /**
     * 单通金额（分）= 接通费 + 计费分钟 × 每分钟费率。
     *
     * @param rawSeconds        实际通话秒数
     * @param connectFeeFen     接通费（分/通），负数按 0 处理
     * @param perMinuteFeeFen   每分钟费率（分/分钟），负数按 0 处理
     */
    public long amountFen(long rawSeconds, long connectFeeFen, long perMinuteFeeFen) {
        // 未接通（实际通话秒数 <= 0）不计接通费，避免为未触达通话收费
        if (rawSeconds <= 0) {
            return 0L;
        }
        long fee = Math.max(0L, connectFeeFen);
        long perMinute = Math.max(0L, perMinuteFeeFen);
        return fee + billableMinutes(rawSeconds) * perMinute;
    }
}
