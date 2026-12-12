package com.itxinfei.callcenter.platform.auth.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.itxinfei.callcenter.platform.auth.service.PermissionService;
import com.itxinfei.callcenter.platform.auth.service.SaPermissionImpl;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 接入配置，只在 itxinfei-callcenter.auth.engine=sa-token 时生效；未配置该属性时不改变现有权限链路。
 */
@Configuration
@ConditionalOnProperty(prefix = "itxinfei-callcenter.auth", name = "engine", havingValue = "sa-token")
public class PlatformAuthConfig implements WebMvcConfigurer {

    private static final String[] DEFAULT_WHITE_LIST = {
            "/auth/login", "/auth/captcha", "/auth/refresh", "/actuator/**",
            "/doc.html", "/swagger-ui/**", "/v3/api-docs/**", "/favicon.ico", "/error"
    };

    @Value("${itxinfei-callcenter.auth.white-list:}")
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
