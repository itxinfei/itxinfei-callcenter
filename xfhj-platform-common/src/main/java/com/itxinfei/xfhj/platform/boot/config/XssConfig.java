package com.itxinfei.xfhj.platform.boot.config;

import com.itxinfei.xfhj.platform.boot.xss.XssFilter;
import com.itxinfei.xfhj.platform.boot.xss.XssProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * XSS 过滤装配
 *
 * @author mr.g
 */
@AutoConfiguration
@EnableConfigurationProperties(XssProperties.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class XssConfig {

    @Bean
    @ConditionalOnMissingBean
    public XssFilter xssFilter(XssProperties xssProperties) {
        return new XssFilter(xssProperties);
    }
}
