package com.itxinfei.callcenter.platform.log.config;

import com.itxinfei.callcenter.platform.log.filter.RequestLoggingFilter;
import com.itxinfei.callcenter.platform.log.property.XfhjLogProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * 请求日志装配：注册请求访问过滤器。
 *
 * @author mr.g
 */
@AutoConfiguration
@EnableConfigurationProperties(XfhjLogProperties.class)
public class RequestLogConfig {

    @Bean
    public FilterRegistrationBean<RequestLoggingFilter> requestLoggingFilter(XfhjLogProperties logProperties) {
        FilterRegistrationBean<RequestLoggingFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new RequestLoggingFilter(logProperties));
        registration.addUrlPatterns("/*");
        registration.setName("requestLoggingFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
