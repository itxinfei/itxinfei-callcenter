package com.itxinfei.callcenter.platform.feign.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;
import com.itxinfei.callcenter.platform.feign.config.interceptor.RestTemplateInterceptor;

import static org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type.SERVLET;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2022-04-22 09:31
 */

@Slf4j
@AutoConfiguration
@ConditionalOnWebApplication(type = SERVLET)
public class RestTemplateConfig {

    @Bean
    @LoadBalanced
    @ConditionalOnMissingBean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder.build();
    }

    @Bean
    public RestTemplateInterceptor restTemplateInterceptor(){
        return new RestTemplateInterceptor();
    }

}
