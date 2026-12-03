package com.itxinfei.xfhj.platform.auth.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.itxinfei.xfhj.platform.auth.service.PermissionService;
import com.itxinfei.xfhj.platform.auth.service.SaPermissionImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 接入配置，只在 xfhj.auth.engine=sa-token 时生效。
 * 默认 legacy：仍由 jpower 的 ShieldUtil / @Function 把守，避免切换未完成时权限静默失效。
 */
@Configuration
@ConditionalOnProperty(prefix = "xfhj.auth", name = "engine", havingValue = "sa-token")
public class PlatformAuthConfig implements WebMvcConfigurer {

    private static final String[] DEFAULT_WHITE_LIST = {
            "/auth/login", "/auth/captcha", "/auth/refresh", "/actuator/**",
            "/doc.html", "/swagger-ui/**", "/v3/api-docs/**", "/favicon.ico", "/error"
    };

    @Value("${xfhj.auth.white-list:}")
    private String[] whiteList;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        String[] effective = (whiteList == null || whiteList.length == 0) ? DEFAULT_WHITE_LIST : whiteList;
        registry.addInterceptor(new SaInterceptor(handle ->
                        SaRouter.match("/**")
                                .notMatch(effective)
                                .check(r -> StpUtil.checkLogin()))
                        .isAnnotation(true))
                .addPathPatterns("/**");
    }

    /**
     * 权限数据源：业务模块实现 PermissionService 后自动接管；未实现时由登录态里的权限兜底。
     */
    @Bean
    @ConditionalOnMissingBean(StpInterface.class)
    public StpInterface stpInterface(ObjectProvider<PermissionService> permissionServiceProvider) {
        return new SaPermissionImpl(permissionServiceProvider.getIfAvailable());
    }
}
