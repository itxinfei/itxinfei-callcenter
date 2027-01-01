package com.itxinfei.callcenter.aster.realtime.failover;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 免费额度模型候选与故障切换配置
 *
 * <p>百炼新人免费额度按「每模型独立 1M token / 90 天」发放，用尽即停（控制台开启"用完即停"后
 * 不会自动转后付费）。把这些型号登记为候选顺序：首选额度耗尽时，下一次建会话自动跳到下一个
 * 仍有额度的同模态型号，而不是整条 AI 链路直接哑掉。</p>
 *
 * <p>配置前缀：{@code itxinfei-callcenter.realtime.model-failover}</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.realtime.model-failover")
public class ModelFailoverProperties {

    /** 总开关：关闭后不做额度标记与候选跳过，模型永远按配置原样使用 */
    private boolean enabled = true;

    /**
     * 额度耗尽标记的自愈时长（小时），默认 24。
     * <br/>免费额度是「一次性总额度」，耗尽后不会次日恢复；保留 TTL 是为了避免平台侧临时限流
     * （也走 429 + 额度类错误码）被误判成永久耗尽后，要等人手工清状态。
     */
    private long ttlHours = 24;

    /** ASR 候选顺序（实时识别） */
    private List<String> asr = new ArrayList<>();

    /** TTS 候选顺序（语音合成） */
    private List<String> tts = new ArrayList<>();

    /** 文本对话模型候选顺序（chat / completions） */
    private List<String> chat = new ArrayList<>();

    /** 端对端实时模型候选顺序 */
    private List<String> realtime = new ArrayList<>();
}
