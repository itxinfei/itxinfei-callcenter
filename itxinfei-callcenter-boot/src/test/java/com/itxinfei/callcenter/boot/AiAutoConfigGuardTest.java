package com.itxinfei.callcenter.boot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * {@link AiAutoConfigGuard} 的启动守门口径：
 * <ul>
 *   <li>没有任何厂商 api-key 时，框架自己的 AI 配置必须被排除（否则 Spring AI 自动配置抛异常起不来）</li>
 *   <li>已有的 spring.autoconfigure.exclude 要保留并去重</li>
 *   <li>配了 dashscope key 时不再排除框架配置</li>
 * </ul>
 */
class AiAutoConfigGuardTest {

    private static final String EXCLUDE_KEY = "spring.autoconfigure.exclude";
    private static final String FRAMEWORK_AI_CONFIG =
            "com.itxinfei.callcenter.aster.ai.config.ChatClientAutoConfiguration";

    private final AiAutoConfigGuard guard = new AiAutoConfigGuard();

    private String excluded(MockEnvironment environment) {
        return environment.getProperty(EXCLUDE_KEY);
    }

    @Test
    void noProviderKey_frameworkAiConfigIsExcluded() {
        // 本机若设置了真实 key，这条语义就不成立，跳过
        assumeTrue(System.getenv("DASHSCOPE_API_KEY") == null && System.getenv("DEEPSEEK_API_KEY") == null);

        MockEnvironment environment = new MockEnvironment();

        guard.postProcessEnvironment(environment, new SpringApplication());

        String value = excluded(environment);
        assertNotNull(value, "无 key 时必须产生排除清单");
        assertTrue(value.contains(FRAMEWORK_AI_CONFIG),
                "框架 AI 配置应被双保险排除，实际: " + value);
    }

    @Test
    void existingExcludeIsPreservedAndDeduped() {
        assumeTrue(System.getenv("DASHSCOPE_API_KEY") == null && System.getenv("DEEPSEEK_API_KEY") == null);

        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(EXCLUDE_KEY, "com.example.Foo, com.example.Foo");

        guard.postProcessEnvironment(environment, new SpringApplication());

        String value = excluded(environment);
        assertNotNull(value);
        assertTrue(value.contains("com.example.Foo"), "已有排除项应保留，实际: " + value);
        assertTrue(value.indexOf("com.example.Foo") == value.lastIndexOf("com.example.Foo"),
                "重复项应去重，实际: " + value);
    }

    @Test
    void dashscopeKeyConfigured_frameworkAiConfigKept() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("spring.ai.dashscope.api-key", "sk-test");

        guard.postProcessEnvironment(environment, new SpringApplication());

        // 配了 key 就不该再排除框架配置（其余无 key 厂商可能仍被排除，这里只针对框架配置）
        String value = excluded(environment);
        boolean frameworkExcluded = value != null && value.contains(FRAMEWORK_AI_CONFIG);
        assertFalse(frameworkExcluded, "配了 dashscope key 后框架配置应保留，实际: " + value);
    }
}
