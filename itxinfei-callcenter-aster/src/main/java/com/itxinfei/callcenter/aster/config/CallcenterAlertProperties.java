package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 告警配置（阈值 + 通道 + 采样节奏）。
 *
 * <p>阈值来源：磁盘 85%、录音失败率 1% 是 docs/72 定稿值；队列积压与悬挂通道阈值
 * 属于运维经验值，先给默认、全部可环境变量覆盖。关闭开关只停告警，不停采集——
 * 指标本身在排查时还有用。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.alert")
public class CallcenterAlertProperties {

    /**
     * 总开关，默认开
     */
    private boolean enabled = true;

    /**
     * 采样间隔（毫秒），默认 60 秒
     */
    private long intervalMs = 60000L;

    /**
     * 启动后首次采样延迟（毫秒），默认 120 秒
     */
    private long initialDelayMs = 120000L;

    /**
     * 同一指标持续异常时的最小提醒间隔（秒），默认 300（5 分钟）——防轰炸
     */
    private long minIntervalSeconds = 300L;

    /**
     * Webhook 地址，留空即不发
     */
    private String webhookUrl = "";

    /**
     * 告警邮件收件人，留空即不发；发送走 MailHelper（itxinfei-callcenter.mail 前缀）
     */
    private String emailTo = "";

    /**
     * 队列积压报警阈值：排队总数达到该值即触发
     */
    private int queueBacklogThreshold = 20;

    /**
     * 悬挂通道报警阈值：一个采样周期内新回收的通道数达到该值即触发
     */
    private int hangingChannelsThreshold = 10;

    /**
     * 磁盘用量报警阈值（百分比），docs/72 定稿 85
     */
    private double diskUsagePercentThreshold = 85D;

    /**
     * 录音回传失败率报警阈值（百分比），docs/72 定稿 1
     */
    private double recordFailRatePercentThreshold = 1D;

}
