package com.itxinfei.callcenter.aster.ai.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import com.itxinfei.callcenter.aster.ai.enums.ChatModelType;
import com.itxinfei.callcenter.aster.ai.enums.PromptLocationType;

/**
 * AI 配置属性
 * <p>
 * 配置示例:
 * <pre>
 * itxinfei-callcenter:
 *   ai:
 *     primary: deepseek  # 默认使用的模型类型
 * </pre>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.ai")
public class AiProperties {

    /**
     * 默认主模型类型（当存在多个模型时使用此模型作为默认）
     * <p>
     * 可选值: deepseek, dashscope, openai, azure-openai, ollama, zhipu
     */
    private ChatModelType primary;
    /**
     * 提示词配置
     */
    private Prompt prompt = new Prompt();

    /**
     * AI 出网调用超时（O-AI-01 / O-T17-02：各 starter 无可用超时配置，统一由 TimeoutChatAdvisor 兜底）
     */
    private ClientTimeout clientTimeout = new ClientTimeout();

    @Data
    public static class Prompt {
        /**
         * 提示词存储位置
         * <p>
         * 可选值: MYBATIS_FLEX, NACOS
         */
        private PromptLocationType location = PromptLocationType.MYBATIS_FLEX;

        /**
         * 数据库表名
         */
        private String databaseTable = "tb_ai_prompt";
        /**
         * Nacos 配置
         */
        private NacosPrompt nacos = new NacosPrompt();

        @Data
        public static class NacosPrompt {
            /**
             * Nacos 配置分组
             */
            private String group = "AI_PROMPT_GROUP";
            /**
             * Nacos 获取配置超时时间
             */
            private Long timeout = 3000L;
        }
    }

    /**
     * AI 出网调用超时口径
     */
    @Data
    public static class ClientTimeout {
        /**
         * ChatClient 同步调用总超时（毫秒），<=0 不限
         * <p>
         * 电话场景宁可快失败也不要长时间静默；默认 60s 覆盖长文本总结类慢请求。
         */
        private long callTimeoutMillis = 60_000L;
        /**
         * ChatClient 流式首个响应块超时（毫秒），<=0 不限
         * <p>
         * 防「连接建立成功但服务端不出 token」的假死。
         */
        private long streamFirstChunkTimeoutMillis = 30_000L;
    }

}
