package com.itxinfei.callcenter.aster.realtime.openaichat;

import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.realtime.cascaded.CascadedAdapter;
import com.itxinfei.callcenter.aster.realtime.cascaded.CascadedSession;
import com.itxinfei.callcenter.aster.realtime.failover.ModelQuotaGuard;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelAdapter;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import com.itxinfei.callcenter.aster.tripartite.property.DashScopeProperty;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.net.URI;

/**
 * OpenAI Chat 兼容适配器（纯文本对话端点，协议 {@value #PROTOCOL}）
 * <br/>
 * 定位：只要 HTTP Chat Completions 端点的大模型「大脑」，不要求厂商提供实时语音能力。
 * 语音段（ASR/TTS）与级联协议相同，复用系统百炼语音配置（{@code ivr.dashscope}），
 * 因此 DeepSeek、智谱、Kimi、百川、MiniMax、阶跃、零一万物等任何 OpenAI 兼容端点都能接。
 * <br/>
 * 与 {@link CascadedAdapter} 的关系：两者跑的是同一套会话链路（见 {@link CascadedAdapter#createSession}），
 * 差别只在端点约束——本协议只接受 http(s) 的 Chat 端点，ws(s) 实时端点请选 openai-realtime 等专用协议。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class OpenAiChatAdapter implements RealtimeModelAdapter {

    /** 接入协议标识（字典 MODEL_PROTOCOL） */
    public static final String PROTOCOL = "openai-chat";

    /** 采样率：与级联一致，上行 8kHz 电话 PCM、下行 TTS 直接合成 8kHz */
    public static final int RATE = CascadedSession.RATE;

    private final DashScopeProperty dashScope;
    private final ObjectMapper objectMapper;
    private final ModelQuotaGuard quotaGuard;

    @Override
    public String provider() {
        // 与 CascadedAdapter 同属"级联"厂商域，仅用于工厂二级兜底路由
        return "cascaded";
    }

    @Override
    public String protocol() {
        return PROTOCOL;
    }

    /**
     * 端点必须是 http(s)：Chat Completions 是普通 HTTP 接口；
     * 填了 ws(s) 说明该模型行应该选 openai-realtime / volc-realtime 等实时协议。
     */
    @Override
    public boolean supports(RealtimeSessionConfig config) {
        if (config == null || Fc.isBlank(config.getUrl())) {
            // 地址为空不在路由期拦，交给 connect() 抛出更明确的错误
            return true;
        }
        try {
            String scheme = URI.create(config.getUrl().trim()).getScheme();
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        } catch (IllegalArgumentException e) {
            log.warn("[OpenAiChat] 模型地址格式不合法，本适配器不支持: {}", config.getUrl());
            return false;
        }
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
        return CascadedAdapter.createSession(config, listener, dashScope, objectMapper, quotaGuard);
    }
}
