package com.itxinfei.callcenter.aster.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册业务租户守卫。
 */
@Configuration
@RequiredArgsConstructor
public class TenantScopeWebConfig implements WebMvcConfigurer {

    private final TenantScopeFilter tenantScopeFilter;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tenantScopeFilter).addPathPatterns("/**");
    }
}
