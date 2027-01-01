package com.itxinfei.callcenter.aster.service.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 计费取整与金额口径（对齐 docs/72 B1 验收：59/61/125 秒三例）。
 *
 * @author itxinfei（心飞为你飞）
 */
class BillingDurationCalculatorTest {

    private final BillingDurationCalculator calculator = new BillingDurationCalculator();

    @Test
    void roundsUpToMinuteBoundaries() {
        // 59 秒 -> 60 秒（不足一分钟按一分钟）
        assertThat(calculator.billableSeconds(59L)).isEqualTo(60L);
        // 61 秒 -> 120 秒
        assertThat(calculator.billableSeconds(61L)).isEqualTo(120L);
        // 125 秒 -> 180 秒
        assertThat(calculator.billableSeconds(125L)).isEqualTo(180L);
    }

    @Test
    void zeroOrNegativeRawIsZero() {
        assertThat(calculator.billableSeconds(0L)).isZero();
        assertThat(calculator.billableSeconds(-5L)).isZero();
    }

    @Test
    void minimumChargeAppliesWhenRoundSmaller() {
        // 自定义 6 秒起收、10 秒取整：3 秒 -> max(6, 10) = 10；11 秒 -> 20
        BillingDurationCalculator custom = new BillingDurationCalculator(6, 10);
        assertThat(custom.billableSeconds(3L)).isEqualTo(10L);
        assertThat(custom.billableSeconds(11L)).isEqualTo(20L);
        assertThat(custom.billableSeconds(6L)).isEqualTo(10L);
    }

    @Test
    void minutesAreCeiledFromBillableSeconds() {
        assertThat(calculator.billableMinutes(59L)).isEqualTo(1L);
        assertThat(calculator.billableMinutes(61L)).isEqualTo(2L);
        assertThat(calculator.billableMinutes(125L)).isEqualTo(3L);
        assertThat(calculator.billableMinutes(0L)).isZero();
    }

    @Test
    void amountAddsConnectFeeAndPerMinuteRate() {
        // 接通费 10 分、每分钟 30 分：59 秒 = 40 分；125 秒 = 10 + 3*30 = 100 分
        assertThat(calculator.amountFen(59L, 10L, 30L)).isEqualTo(40L);
        assertThat(calculator.amountFen(125L, 10L, 30L)).isEqualTo(100L);
        // 未接通不计接通费
        assertThat(calculator.amountFen(0L, 10L, 30L)).isZero();
    }

    @Test
    void negativeFeesAreTreatedAsZero() {
        assertThat(calculator.amountFen(59L, -1L, -1L)).isZero();
    }

    @Test
    void invalidConfigIsRejected() {
        assertThatThrownBy(() -> new BillingDurationCalculator(-1, 60))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BillingDurationCalculator(6, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
