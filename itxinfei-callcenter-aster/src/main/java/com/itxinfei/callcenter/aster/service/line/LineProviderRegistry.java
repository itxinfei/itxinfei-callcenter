package com.itxinfei.callcenter.aster.service.line;

import com.itxinfei.callcenter.aster.config.LineProviderProperties;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderDescriptor;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 线路供应商注册表。启动时校验配置，避免线上把 provider 写成不存在的名字却静默回落到 mock。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LineProviderRegistry {

    private final List<LineProvider> providers;
    private final LineProviderProperties properties;
    private final Map<String, LineProvider> providerMap = new LinkedHashMap<>();

    @PostConstruct
    public void init() {
        for (LineProvider provider : providers) {
            String code = provider.descriptor().getCode();
            if (code == null || code.isBlank()) {
                throw new IllegalStateException("线路供应商标识不能为空: " + provider.getClass().getName());
            }
            LineProvider previous = providerMap.putIfAbsent(code, provider);
            if (previous != null) {
                throw new IllegalStateException("线路供应商标识重复: " + code
                        + "，冲突实现: " + previous.getClass().getName()
                        + " / " + provider.getClass().getName());
            }
        }
        if (providerMap.isEmpty()) {
            throw new IllegalStateException("没有可用的线路供应商实现");
        }
        if (properties.getProvider() == null || properties.getProvider().isBlank()) {
            // 生产收口：显式要求配置时不允许静默走 mock（Boot 实际仍是 dev profile，profile 判据不可靠）
            if (Boolean.TRUE.equals(properties.getProviderRequired())) {
                throw new IllegalStateException("线路供应商未配置且已开启 provider-required，拒绝以 mock 静默兜底；可用: "
                        + String.join(", ", providerMap.keySet()));
            }
            properties.setProvider("mock");
            log.warn("[LineProvider] provider 未配置，按开发环境口径回落 mock；生产请设置 itxinfei-callcenter.line.provider 或将 provider-required 置 true。可用: {}",
                    String.join(", ", providerMap.keySet()));
        }
        if (!providerMap.containsKey(properties.getProvider())) {
            throw new IllegalStateException("配置的线路供应商不存在: " + properties.getProvider()
                    + "，可用: " + String.join(", ", providerMap.keySet()));
        }
        log.info("[LineProvider] 已装配 {} 个供应商，当前激活: {}，可用: {}",
                providerMap.size(), properties.getProvider(), String.join(", ", providerMap.keySet()));
    }

    /**
     * 当前激活供应商。启动时已校验，这里可以直接返回。
     */
    public LineProvider active() {
        return providerMap.get(properties.getProvider());
    }

    public Optional<LineProvider> find(String code) {
        if (code == null || code.isBlank()) {
            return Optional.of(active());
        }
        return Optional.ofNullable(providerMap.get(code.trim()));
    }

    public List<LineProviderDescriptor> catalog() {
        return providerMap.values().stream().map(LineProvider::descriptor).toList();
    }

    public List<String> codes() {
        return List.copyOf(providerMap.keySet());
    }
}
