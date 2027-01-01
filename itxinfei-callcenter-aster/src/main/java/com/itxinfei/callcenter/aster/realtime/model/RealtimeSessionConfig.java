package com.itxinfei.callcenter.aster.realtime.model;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import io.swagger.v3.oas.annotations.media.Schema;
import jodd.util.StringPool;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 端对端实时对话会话配置（厂商中立的值对象）
 * <br/>
 * 屏蔽具体厂商实体（如智能体 DO），高层编排与低层厂商适配器均只依赖本配置（依赖倒置）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Data
@Accessors(chain = true)
public class RealtimeSessionConfig {

    /** 电话场景默认采样率（8kHz 16位单声道 PCM） */
    public static final int DEFAULT_SAMPLE_RATE = 8000;

    /** 智能体ID */
    private Long agentId;

    /** 厂商标识（字典 MODEL_PROVIDER，用于展示与兜底路由） */
    private String provider;

    /**
     * 接入协议（字典 MODEL_PROTOCOL，用于策略路由）
     * <br/>
     * 为空时由 {@link RealtimeModelAdapterFactory} 按 {@code openai-realtime} 兜底，兼容存量数据。
     */
    private String protocol;

    /** 模型名称 */
    private String model;

    /** API KEY */
    private String apiKey;

    /** 自定义服务地址（为空走厂商默认地址） */
    private String url;

    /** 音色 */
    private String voice;

    /**
     * 模型配置页填的单通时长上限（秒），null 表示继承智能体 modelParams 或代码默认
     * <br/>
     * 与 {@link #modelParams} 里的 maxCallSeconds 是"模型级 > 智能体级"的覆盖关系：
     * 运维在模型配置页填了数字就以它为准，页面上比 JSON 好改、也不容易写错格式。
     */
    private Integer modelMaxCallSeconds;

    /** 模型配置页填的单日累计上限（秒），null 表示继承 */
    private Integer modelMaxDailySeconds;

    /** 系统提示词 */
    private String instructions;

    /**
     * 开场语（渲染后的最终文本，为空则由模型基于提示词主动开场）
     * <br/>
     * 会话启动后由系统内部自动注入对话流，作为第一轮模型响应自然朗读，
     * 外部调用方无需显式驱动播报
     */
    private String greeting;

    /** 服务端 VAD 检测阈值 */
    private Double turnDetectionThreshold;

    /** VAD 断句静音时长（ms） */
    private Integer silenceDurationMs;

    /** 静默引导超时（ms），null 或 ≤0 代表禁用静默监控 */
    private Integer idleTimeoutMs;

    /**
     * 连续静默几次后挂机，null 或 ≤0 代表只引导不挂机
     */
    @Schema(description = "静默提示几次挂机")
    private Integer idleHangupCount;

    /**
     * 静默挂机结束语，为空代表由模型自动生成
     */
    @Schema(description = "静默挂机结束语")
    private String idleHangupText;

    /**
     * 模型特异性参数
     * <br/>
     * Omni:turnDetectionType(server_vad/semantic_vad);
     * <br/>
     * Audio:enableSpeechEmotion/maxHistoryTurns/turnDetectionType(server_vad/smart_turn)/
     * voiceprintAudioUrls(仅smart_turn,说话人增强声纹URL,≤5个)/enableSearch(联网搜索,与tools互斥)/searchEnableSource(返回搜索来源)
     */
    @Schema(description = "模型特异性参数")
    private Map<String, Object> modelParams = new HashMap<>(0);

    /**
     * Function Calling 工具定义列表（OpenAI Realtime tools 结构）
     * <br/>
     * 为空则不下发 tools，模型不触发工具调用
     */
    private List<Map<String, Object>> tools = new ArrayList<>();

    /**
     * 从智能体配置构建会话配置
     */
    public static RealtimeSessionConfig from(AgentDO agent, ModelDO modelDO, Map<String, Object> dynamicVars) {
        RealtimeSessionConfig config = new RealtimeSessionConfig()
                .setGreeting(StringSubstitutor.replace(agent.getGreeting(), dynamicVars))
                .setAgentId(agent.getId())
                .setProvider(agent.getProvider())
                .setProtocol(modelDO.getProtocol())
                .setModel(modelDO.getModel())
                .setApiKey(modelDO.getApiKey())
                .setUrl(modelDO.getUrl())
                .setVoice(agent.getVoice())
                .setInstructions(StringSubstitutor.replace(agent.getInstructions(), dynamicVars))
                .setTurnDetectionThreshold(agent.getTurnDetectionThreshold())
                .setSilenceDurationMs(agent.getSilenceDurationMs())
                .setIdleTimeoutMs(agent.getIdleTimeoutMs())
                .setIdleHangupCount(agent.getIdleHangupCount())
                .setIdleHangupText(StringSubstitutor.replace(agent.getIdleHangupText(), dynamicVars))
                // 额度上限：模型配置页优先，null 才回落智能体 modelParams / 代码默认
                .setModelMaxCallSeconds(modelDO.getMaxCallSeconds())
                .setModelMaxDailySeconds(modelDO.getMaxDailySeconds());
        if (Fc.notNull(agent.getModelParams())) {
            config.setModelParams(agent.getModelParams());
        }
        return config;
    }

    /** 是否配置了工具调用 */
    public boolean hasTools() {
        return Fc.isNotEmpty(tools);
    }

    /** 是否配置了开场语 */
    public boolean hasGreeting() {
        return Fc.isNotBlank(greeting);
    }

    /** 静默引导是否启用（超时值有效） */
    public boolean isIdleEnabled() {
        return Fc.notNull(idleTimeoutMs) && idleTimeoutMs > 0;
    }

    /** 静默挂机是否启用（需静默引导启用且次数有效） */
    public boolean isIdleHangupEnabled() {
        return isIdleEnabled() && Fc.notNull(idleHangupCount) && idleHangupCount > 0;
    }

    /** 是否配置了静默挂机结束语 */
    public boolean hasIdleHangupText() {
        return Fc.isNotBlank(idleHangupText);
    }

    // ─────────────────────────── 额度硬止损（零 DB 迁移，全部走 modelParams） ───────────────────────────

    /** 单通电话默认时长上限（秒）：5 分钟，够一轮完整对话，又拦住"聊着聊着忘了挂"的漏损 */
    public static final long DEFAULT_MAX_CALL_SECONDS = 300L;

    /** 额度超限时的默认结束语 */
    public static final String DEFAULT_QUOTA_TEXT = "本次通话时长已达上限，我们先聊到这里，再见。";

    /**
     * 单通电话时长上限（秒）
     * <br/>
     * 优先级：模型配置页 {@link #modelMaxCallSeconds} → 智能体 {@code modelParams.maxCallSeconds}
     * → 默认 {@link #DEFAULT_MAX_CALL_SECONDS}；<b>≤0 表示不限</b>（自建模型/内网部署时按需放开）。
     */
    public long maxCallSeconds() {
        if (modelMaxCallSeconds != null) {
            return modelMaxCallSeconds;
        }
        return paramAsLong("maxCallSeconds", DEFAULT_MAX_CALL_SECONDS);
    }

    /**
     * 单日累计时长上限（秒）
     * <br/>
     * 优先级：模型配置页 {@link #modelMaxDailySeconds} → 智能体 {@code modelParams.maxDailySeconds}
     * → 默认 {@link com.itxinfei.callcenter.aster.realtime.budget.RealtimeQuotaManager#DEFAULT_MAX_DAILY_SECONDS}；
     * <b>≤0 表示不限</b>。
     */
    public long maxDailySeconds() {
        if (modelMaxDailySeconds != null) {
            return modelMaxDailySeconds;
        }
        return paramAsLong("maxDailySeconds",
                com.itxinfei.callcenter.aster.realtime.budget.RealtimeQuotaManager.DEFAULT_MAX_DAILY_SECONDS);
    }

    /**
     * 额度用尽时的结束语
     * <br/>
     * 取 {@code modelParams.quotaHangupText}，为空回落 {@link #DEFAULT_QUOTA_TEXT}。
     */
    public String quotaHangupText() {
        Object value = modelParams == null ? null : modelParams.get("quotaHangupText");
        String text = value == null ? StringPool.EMPTY : String.valueOf(value).trim();
        return text.isEmpty() ? DEFAULT_QUOTA_TEXT : text;
    }

    /** 单通时长上限是否生效 */
    public boolean isCallLimitEnabled() {
        return maxCallSeconds() > 0;
    }

    /**
     * 从 modelParams 读数值参数（JSON 反序列化后可能是 Integer/Long/Double/String，统一容错）
     */
    private long paramAsLong(String key, long defaultValue) {
        if (modelParams == null) {
            return defaultValue;
        }
        Object value = modelParams.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            log.warn("[Realtime] modelParams.{} 不是合法数字（{}），回落默认值 {}", key, value, defaultValue);
            return defaultValue;
        }
    }
}
