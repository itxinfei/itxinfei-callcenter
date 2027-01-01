package com.itxinfei.callcenter.aster.monitor.alert;

/**
 * 告警指标名与样本。
 *
 * <p>指标名单一出处：新增指标只在这里加常量，采样器按常量产出 {@link Sample}，
 * 避免字符串散在多处拼错后状态机认不出。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class AlertMetric {

    /** AMI 连接：1=已连接，0=断开（低于阈值即异常） */
    public static final String AMI_CONNECTED = "ami_connected";

    /** AGI 端口可达：1=可连，0=连不上（低于阈值即异常） */
    public static final String AGI_REACHABLE = "agi_reachable";

    /** 队列排队总数 */
    public static final String QUEUE_BACKLOG = "queue_backlog";

    /** 一个采样周期内新回收的悬挂通道数 */
    public static final String HANGING_CHANNELS = "hanging_channels";

    /** 磁盘用量百分比（取各挂载点最大值） */
    public static final String DISK_USAGE = "disk_usage";

    /** 录音回传失败率百分比 */
    public static final String RECORD_FAIL_RATE = "record_upload_fail_rate";

    private AlertMetric() {
    }

    /**
     * 单个指标的采样值与判定口径。
     *
     * @param name          指标名，取自本类常量
     * @param value         当前值
     * @param threshold     阈值
     * @param lowerIsWorse  true=低于阈值为异常（连通类）；false=高于等于阈值为异常（容量/失败类）
     * @param detail        补充说明，进告警正文帮助定位
     */
    public record Sample(String name, double value, double threshold,
                         boolean lowerIsWorse, String detail) {

        /** 是否命中阈值；判定逻辑统一在 {@link AlertRule}，避免各处重复写方向 */
        public boolean breached() {
            return AlertRule.breached(value, threshold, lowerIsWorse);
        }
    }
}
