package com.itxinfei.callcenter.aster.tripartite.volcengine.realtime;

import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelAdapter;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 火山引擎豆包端到端实时语音（Seeduplex 全双工）适配策略
 *
 * <p>
 * 协议特征：纯 JSON 文本帧的 Realtime 事件流（session.create / input_audio_buffer.append /
 * response.output_audio.delta），固定 16kHz 输入、24kHz 输出，鉴权头 X-Api-Key。
 * </p>
 * <p>
 * 与百炼 Omni 的 openai-realtime 不同，本协议是火山自有事件语义，
 * 因此单列一个适配器，由 {@code call_model.protocol = volc-realtime} 路由。
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 * @see VolcRealtimeSession
 */
@Slf4j
@Component
@Order(3)
public class VolcRealtimeAdapter implements RealtimeModelAdapter {

    /** 厂商标识（字典 MODEL_PROVIDER） */
    public static final String PROVIDER = "volcengine";

    /** 接入协议（字典 MODEL_PROTOCOL） */
    public static final String PROTOCOL = "volc-realtime";

    /** 固定输入采样率（Hz），火山只接受 16k */
    public static final int INPUT_RATE = 16000;

    /** 固定输出采样率（Hz），火山只支持 24k */
    public static final int OUTPUT_RATE = 24000;

    /** 默认连接地址（后台不填 url 时使用） */
    public static final String DEFAULT_URL = "wss://openspeech.bytedance.com/api/v3/duplex/realtime/dialogue";

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public String protocol() {
        return PROTOCOL;
    }

    /**
     * 后台把接入协议选成 volc-realtime 时由工厂直接路由到本适配器；
     * 这里再兜一层厂商与域名判断，避免 url 配了火山地址但协议留空时落到 Omni 适配器。
     */
    @Override
    public boolean supports(RealtimeSessionConfig config) {
        if (config == null) {
            return false;
        }
        if (Fc.isNotBlank(config.getUrl()) && config.getUrl().toLowerCase().contains("openspeech.bytedance.com")) {
            return true;
        }
        return PROVIDER.equalsIgnoreCase(Fc.toStr(config.getProvider()));
    }

    @Override
    public Integer getInputSampleRate(RealtimeSessionConfig config) {
        return INPUT_RATE;
    }

    @Override
    public Integer getOutputSampleRate(RealtimeSessionConfig config) {
        return OUTPUT_RATE;
    }

    @Override
    public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        return new VolcRealtimeSession(config, listener);
    }
}
