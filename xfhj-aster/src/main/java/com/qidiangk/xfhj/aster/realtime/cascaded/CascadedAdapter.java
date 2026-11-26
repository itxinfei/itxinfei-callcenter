package com.qidiangk.xfhj.aster.realtime.cascaded;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qidiangk.xfhj.aster.realtime.model.RealtimeModelAdapter;
import com.qidiangk.xfhj.aster.realtime.model.RealtimeModelSession;
import com.qidiangk.xfhj.aster.realtime.model.RealtimeSessionConfig;
import com.qidiangk.xfhj.aster.realtime.model.RealtimeSessionListener;
import com.qidiangk.xfhj.aster.tripartite.property.DashScopeProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 级联模式适配器（ASR + 文本大模型 + TTS）
 * <br/>
 * 与端对端实时模型并列，承担 {@code cascaded} 协议：只要后台模型的接入协议选「级联」，
 * 无论厂商填哪家，都走本适配器——对话模型换成任何 OpenAI 兼容端点（DeepSeek、智谱、Kimi、
 * 火山方舟、百川、阶跃、零一万物等）只改后台数据，不用改代码。
 * <br/>
 * ASR 与 TTS 复用项目已有的百炼语音能力（{@code ivr.dashscope} 配置），采样率固定 8kHz 对接电话。
 *
 * @author mr.g
 * @see CascadedSession
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class CascadedAdapter implements RealtimeModelAdapter {

    /** 接入协议标识（字典 MODEL_PROTOCOL） */
    public static final String PROTOCOL = "cascaded";

    /** 采样率：上行电话 8kHz、下行 TTS 直接合成 8kHz，全程不做重采样 */
    public static final int RATE = CascadedSession.RATE;

    private final DashScopeProperty dashScope;
    private final ObjectMapper objectMapper;

    @Override
    public String provider() {
        return "cascaded";
    }

    @Override
    public String protocol() {
        return PROTOCOL;
    }

    @Override
    public boolean supports(RealtimeSessionConfig config) {
        return config != null;
    }

    @Override
    public Integer getOutputSampleRate(RealtimeSessionConfig config) {
        return RATE;
    }

    @Override
    public Integer getInputSampleRate(RealtimeSessionConfig config) {
        return RATE;
    }

    @Override
    public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        return new CascadedSession(config, listener, dashScope, objectMapper);
    }
}
