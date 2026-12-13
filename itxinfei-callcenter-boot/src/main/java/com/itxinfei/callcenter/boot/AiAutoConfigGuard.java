package com.itxinfei.callcenter.boot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 大模型配置守门人：启动最早期按厂商判断「这个 provider 到底配没配 key」。
 * <p>
 * Spring AI 的模型自动配置在 api-key 为空时会直接抛异常，导致整个应用起不来——
 * 这是开源项目最大的首屏门槛。这里在自动配置装配之前把「没配 key 的厂商」整体排除：
 * 不配 key 也能启动，话务、工单、界面全部可用，只有 AI 意图/情绪/槽位节点降级；
 * 哪个厂商配了 key，哪个厂商的模型就照常装载。
 * <p>
 * 排除清单不写死类名：扫 classpath 上的自动配置注册文件，按包结构推断厂商，
 * 再查 {@code spring.ai.<vendor>.api-key}，避免厂商版本升级后漏排。
 */
public class AiAutoConfigGuard implements EnvironmentPostProcessor, Ordered {

    private static final Logger log = LoggerFactory.getLogger(AiAutoConfigGuard.class);

    private static final String EXCLUDE_KEY = "spring.autoconfigure.exclude";
    private static final String API_KEY_SUFFIX = ".api-key";

    /** Spring Boot 3 的自动配置注册文件（每个 jar 各一份） */
    private static final String AUTO_CONFIG_IMPORTS =
            "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports";

    private static final String DASHSCOPE_PKG = "com.alibaba.cloud.ai.autoconfigure.";
    private static final String SPRING_AI_MODEL_PKG = "org.springframework.ai.model.";
    private static final String FRAMEWORK_AI_PKG = "com.itxinfei.callcenter.aster.ai.config";

    /** 不依赖 API key 的同前缀配置，必须保留 */
    private static final List<String> KEEP_PREFIXES = List.of(
            "org.springframework.ai.model.tool");

    /**
     * 包结构第 5 段如果是「能力段」而不是厂商名，说明这是 Spring AI 自己的基础设施
     * （ChatClient 构建器、向量库、记忆、重试等），不依赖任何 API key，必须保留。
     * 早期版本漏了这一层，把 chat.client 一并排掉，jpower 的 ChatClients 就缺依赖装不起来。
     */
    private static final java.util.Set<String> INFRA_SEGMENTS = java.util.Set.of(
            "chat", "embedding", "image", "audio", "moderation", "tool",
            "retry", "observation", "memory", "vectorstore", "mcp", "function");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> excludes = new ArrayList<>();
        String existing = environment.getProperty(EXCLUDE_KEY);
        if (existing != null && !existing.isBlank()) {
            for (String item : existing.split(",")) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty() && !excludes.contains(trimmed)) {
                    excludes.add(trimmed);
                }
            }
        }

        boolean anyVendorReady = false;
        boolean dashscopeReady = hasApiKey(environment, "dashscope");
        log.info("[itxinfei-callcenter] ai provider check: dashscope={}, deepseek={}",
                dashscopeReady ? "configured" : "absent",
                hasApiKey(environment, "deepseek") ? "configured" : "absent");
        for (String className : scanAutoConfigurations()) {
            boolean keep = KEEP_PREFIXES.stream().anyMatch(className::startsWith);
            if (keep) {
                continue;
            }

            String vendor = vendorOf(className);
            if (vendor != null) {
                if (hasApiKey(environment, vendor)) {
                    anyVendorReady = true;
                } else {
                    addUnique(excludes, className);
                }
                continue;
            }

            // 框架自己的 AI 配置：没有任何厂商可用时整体跳过
            if (className.startsWith(FRAMEWORK_AI_PKG) && !dashscopeReady) {
                addUnique(excludes, className);
            }
        }
        // 双保险：dashscope 没 key 时确保框架 AI 配置被排除（即使注册文件里没有该行）
        if (!dashscopeReady) {
            addUnique(excludes, "com.itxinfei.callcenter.aster.ai.config.ChatClientAutoConfiguration");
        }

        if (excludes.isEmpty()) {
            return;
        }

        Map<String, Object> guarded = new LinkedHashMap<>();
        // 必须是逗号分隔的字符串：写成 List 时 getProperty 会返回 "[a, b]"，
        // Boot 按逗号切分后每项都带方括号，排除匹配不上任何类名（等于没排除）
        guarded.put(EXCLUDE_KEY, String.join(",", excludes));
        environment.getPropertySources().addFirst(new MapPropertySource("callcenterAiAutoConfigGuard", guarded));

        log.info("[itxinfei-callcenter] skipped {} AI auto-configuration(s) whose provider has no api-key{}",
                excludes.size(),
                anyVendorReady ? "; provider configured, AI models enabled."
                        : "; set spring.ai.dashscope.api-key to enable AI.");
    }

    /** 从自动配置类名推断厂商，取不到返回 null */
    private String vendorOf(String className) {
        String[] parts = className.split("\\.");
        // com.alibaba.cloud.ai.autoconfigure.<vendor>.Xxx → 厂商在第 6 段
        // org.springframework.ai.model.<vendor>.autoconfigure.Xxx → 厂商在第 5 段
        int index;
        if (className.startsWith(DASHSCOPE_PKG)) {
            index = 5;
        } else if (className.startsWith(SPRING_AI_MODEL_PKG)) {
            index = 4;
        } else {
            return null;
        }
        String segment = parts.length > index ? parts[index] : null;
        if (segment == null || INFRA_SEGMENTS.contains(segment)) {
            return null;
        }
        return segment;
    }

    private boolean hasApiKey(ConfigurableEnvironment environment, String vendor) {
        String key = environment.getProperty("spring.ai." + vendor + API_KEY_SUFFIX);
        if (key != null && !key.isBlank()) {
            return true;
        }
        // 这个阶段执行得很早，yml 里的 ${DASHSCOPE_API_KEY:} 占位符可能还没解析出来。
        // 按 Spring AI 的约定各厂商都是 <VENDOR>_API_KEY 环境变量，直接兜底读一次。
        String envName = vendor.toUpperCase().replace('-', '_') + "_API_KEY";
        String envValue = System.getenv(envName);
        return envValue != null && !envValue.isBlank();
    }

    private void addUnique(List<String> list, String value) {
        if (!list.contains(value)) {
            list.add(value);
        }
    }

    /** 扫描 classpath 上所有自动配置注册文件，收集类名 */
    private List<String> scanAutoConfigurations() {
        List<String> classes = new ArrayList<>();
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = AiAutoConfigGuard.class.getClassLoader();
        }
        try {
            Enumeration<URL> resources = loader.getResources(AUTO_CONFIG_IMPORTS);
            while (resources.hasMoreElements()) {
                URL url = resources.nextElement();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(url.openStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String className = line.trim();
                        if (className.isEmpty() || className.startsWith("#")) {
                            continue;
                        }
                        addUnique(classes, className);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[itxinfei-callcenter] Failed to scan auto-configuration imports", e);
        }
        return classes;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
