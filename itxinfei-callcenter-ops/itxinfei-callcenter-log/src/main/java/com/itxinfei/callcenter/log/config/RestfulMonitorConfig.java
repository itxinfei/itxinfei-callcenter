package com.itxinfei.callcenter.log.config;

import lombok.AllArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.itxinfei.callcenter.log.interceptor.AuthInterceptor;
import com.itxinfei.callcenter.log.interceptor.LogInterceptor;
import com.itxinfei.callcenter.log.interceptor.RollbackInterceptor;
import com.itxinfei.callcenter.log.properties.MonitorRestfulProperties;

/**
 * @Description 接口监控拦截器配置
 * @Author 心飞为你飞
 * @Date 2021/4/1 0001 22:26
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MonitorRestfulProperties.class)
@AllArgsConstructor
public class RestfulMonitorConfig {

    @Bean
    @ConditionalOnMissingBean
    public RollbackInterceptor rollbackInterceptor(){
        return new RollbackInterceptor();
    }

    @Bean
    public AuthInterceptor authInterceptor(MonitorRestfulProperties properties){
        return new AuthInterceptor(properties.getAuth());
    }

    @Bean
    public LogInterceptor logInterceptor(){
        return new LogInterceptor();
    }

}
