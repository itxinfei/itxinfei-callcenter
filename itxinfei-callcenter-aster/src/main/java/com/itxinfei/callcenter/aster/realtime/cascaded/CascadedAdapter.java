package com.itxinfei.callcenter.aster.realtime.cascaded;

import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelAdapter;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import com.itxinfei.callcenter.aster.realtime.failover.ModelQuotaGuard;
import com.itxinfei.callcenter.aster.tripartite.property.DashScopeProperty;
import com.itxinfei.callcenter.platform.util.BeanUtil;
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
 * @author itxinfei（心飞为你飞）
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
    private final ModelQuotaGuard quotaGuard;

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
        return createSession(config, listener, dashScope, objectMapper, quotaGuard);
    }

    /**
     * 构建级联会话（cascaded / openai-chat 两个协议共用，避免复制选型逻辑）。
     *
     * @param dashScope     全局语音配置（ASR/TTS）
     * @param objectMapper  JSON 序列化器
     * @param quotaGuard    免费额度守卫
     */
    public static RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener,
            DashScopeProperty dashScope, ObjectMapper objectMapper, ModelQuotaGuard quotaGuard) {
        // 建会话前按额度守卫挑型号：默认型号被标记耗尽时自动切备用，避免整通电话建不起来
        DashScopeProperty effective = copyForSession(dashScope);
        String asrModel = quotaGuard.pickCandidate(ModelQuotaGuard.Modal.ASR,
                effective.getAsrOption().getModel());
        if (asrModel != null) {
            effective.getAsrOption().setModel(asrModel);
        }
        String ttsModel = quotaGuard.pickCandidate(ModelQuotaGuard.Modal.TTS,
                effective.getTtsOption().getModel());
        if (ttsModel != null) {
            effective.getTtsOption().setModel(ttsModel);
        }
        return new CascadedSession(config, listener, effective, objectMapper, quotaGuard);
    }

    /** 复制全局配置，避免选型结果污染其他会话 */
    private static DashScopeProperty copyForSession(DashScopeProperty dashScope) {
        DashScopeProperty copy = BeanUtil.copyProperties(dashScope, DashScopeProperty.class);
        copy.setAsrOption(BeanUtil.copyProperties(
                dashScope.getAsrOption(), DashScopeProperty.AsrOption.class));
        copy.setTtsOption(BeanUtil.copyProperties(
                dashScope.getTtsOption(), DashScopeProperty.TtsOption.class));
        return copy;
    }
}
