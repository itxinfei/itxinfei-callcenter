package com.itxinfei.callcenter.platform.boot.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.EnableAsync;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 异步启用守卫。
 *
 * <p>背景（2026-12-30 运行态实测）：单体 boot 的 {@code @Async} 此前并没有显式启用，
 * 而是靠 {@code BootStartApplication} 的 {@code scanBasePackages = "com.itxinfei.callcenter"}
 * 把 aster 启动类（{@code CallcenterAsterStartApplication} 上有 {@code @EnableAsync}）当配置组件
 * 扫进来才生效——日志线程名 {@code itxinfei-callcenter-async-*} 证明其生效，但这条链路依赖巧合：
 * aster 启动类改名/加条件/调整扫描边界后，boot 的异步会静默退化为同步。
 *
 * <p>故 {@code @EnableAsync} 收归 platform-common 的异步装配类，本用例守住这个启用点不被挪走。
 */
class AsyncSupportConfigTest {

    @Test
    void enableAsyncMustBeDeclaredOnPlatformAsyncSupport() {
        EnableAsync enableAsync = AsyncSupportConfig.class.getAnnotation(EnableAsync.class);
        assertNotNull(enableAsync,
                "AsyncSupportConfig 必须显式声明 @EnableAsync，不能依赖 boot 扫描 aster 启动类的巧合");
    }
}
