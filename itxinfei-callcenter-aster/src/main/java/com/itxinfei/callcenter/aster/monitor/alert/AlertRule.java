package com.itxinfei.callcenter.aster.monitor.alert;

/**
 * 阈值判定纯函数。
 *
 * <p>单独成类是为了能脱离 Spring 与真实指标做单测：阈值方向（高于/低于）由
 * {@code lowerIsWorse} 决定，写错方向是最常见的告警失效原因。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class AlertRule {

    private AlertRule() {
    }

    /**
     * 是否命中阈值。
     *
     * @param value         当前值
     * @param threshold     阈值
     * @param lowerIsWorse  true=低于阈值为异常；false=大于等于阈值为异常
     */
    public static boolean breached(double value, double threshold, boolean lowerIsWorse) {
        return lowerIsWorse ? value < threshold : value >= threshold;
    }

    /**
     * 人话描述命中情况，用于告警正文。
     */
    public static String describe(AlertMetric.Sample sample) {
        String direction = sample.lowerIsWorse()
                ? "低于阈值 " + sample.threshold()
                : "达到阈值 " + sample.threshold();
        return sample.name() + "=" + trim(sample.value()) + "（" + direction + "）"
                + (sample.detail() == null || sample.detail().isBlank() ? "" : "，" + sample.detail());
    }

    /** 去掉小数点后无意义的 0，避免「1.0」这种读数 */
    private static String trim(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }
}
