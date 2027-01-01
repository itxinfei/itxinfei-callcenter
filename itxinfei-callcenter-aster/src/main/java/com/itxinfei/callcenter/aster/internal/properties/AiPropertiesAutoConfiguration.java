package com.itxinfei.callcenter.aster.internal.properties;

import com.itxinfei.callcenter.aster.ai.properties.AiProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 显式注册 {@link AiProperties}。
 * <p>
 * ChatClientAutoConfiguration / PromptAutoConfiguration 上虽已标注
 * {@code @EnableConfigurationProperties(AiProperties.class)}，但在当前装配路径下属性 bean 未被注册，
 * 导致 AI 相关 bean 创建时报 "required a bean of type AiProperties that could not be found"。
 * 这里独立声明，保证任何装配顺序下属性 bean 都存在。
 * <p>
 * 该配置不依赖任何 API key，始终注册；是否真正启用 AI 模型由 AiAutoConfigGuard 按 key 决定。
 *
 * @author itxinfei（心飞为你飞）
 */
@AutoConfiguration
@EnableConfigurationProperties(AiProperties.class)
public class AiPropertiesAutoConfiguration {
}
