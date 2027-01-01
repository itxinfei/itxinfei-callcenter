package com.itxinfei.callcenter.aster.tripartite.dashscope.realtime;

import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelAdapter;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;

/**
 * Omni开源模型使用VLLM推理框架 协议端对端实时模型适配策略
 *
 * <p>
 * 模型地址：<a href="https://huggingface.co/Qwen/Qwen3-Omni-30B-A3B-Instruct">Qwen3-Omni-30B-A3B-Instruct</a>
 * <p>
 * VLLM推理框架地址：<a href="https://github.com/vllm-project/vllm-omni">vllm-omni</a>
 *
 * @author itxinfei（心飞为你飞）
 * @see VllmOmniSession
 */
@Slf4j
@Component
@Order(1)
public class VllmOmniAdapter implements RealtimeModelAdapter {

    /** 厂商标识（仅作展示与二级兜底） */
    public static final String PROVIDER = "dashscope";

    /** 接入协议：OpenAI Realtime 事件流（百炼 Omni / vLLM-omni / OpenAI 实时 / 任何兼容端点） */
    public static final String PROTOCOL = "openai-realtime";

    /** 固定输入采样率（Hz） */
    public static final int INPUT_RATE = 16000;

    /** 固定输出采样率（Hz） */
    public static final int OUTPUT_RATE = 24000;

    /**
     * 阿里云百炼网关域名（公网默认 / 海外 / 工作空间专属）
     * <br/>
     * 百炼 Omni 与 vLLM-omni 走的是同一套 OpenAI Realtime 事件流（session.update / input_audio_buffer.append /
     * response.audio.delta），差别只在地址，所以两类地址共用本适配器，仅日志前缀区分。
     */
    private static final String[] BAILIAN_DOMAINS = {
            "dashscope.aliyuncs.com", "dashscope-intl.aliyuncs.com", "maas.aliyuncs.com"
    };

    @Override
    public String provider() {
        return PROVIDER;
    }

    /**
     * 本适配器承担 OpenAI Realtime 协议家族，与具体厂商解耦：
     * 只要后台模型的接入协议填 {@code openai-realtime}，地址指向百炼专属网关、自建 vLLM-omni
     * 或任何兼容该事件流的端点，都走这里。
     */
    @Override
    public String protocol() {
        return PROTOCOL;
    }

    /**
     * 一律接管 dashscope 厂商的会话。
     * <br/>
     * url 为空时由 SDK 走百炼公网默认地址；url 为百炼专属网关（含 maas.aliyuncs.com）；
     * url 为自建 vLLM-omni 时由同一 session 实现接管。
     */
    @Override
    public boolean supports(RealtimeSessionConfig config) {
        if (config == null) {
            return false;
        }
        if (Fc.isNotBlank(config.getUrl()) && StringUtil.containsAnyIgnoreCase(config.getUrl(), BAILIAN_DOMAINS)) {
            log.debug("[Realtime] 命中百炼网关地址，使用 Omni 协议适配器: {}", config.getUrl());
        }
        return true;
    }

    @Override
    public Integer getOutputSampleRate(RealtimeSessionConfig config) {
        return OUTPUT_RATE;
    }

    @Override
    public Integer getInputSampleRate(RealtimeSessionConfig config) {
        return INPUT_RATE;
    }

    @Override
    public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        return new VllmOmniSession(config, listener);
    }
}
