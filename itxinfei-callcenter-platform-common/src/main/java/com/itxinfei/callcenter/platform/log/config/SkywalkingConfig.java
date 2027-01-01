package com.itxinfei.callcenter.platform.log.config;

import com.itxinfei.callcenter.platform.log.apm.SkywalkingApmProperties;
import com.itxinfei.callcenter.platform.log.apm.SkywalkingHttpInfoFilter;
import org.springframework.context.annotation.Bean;

/**
 * Skywalking APM 过滤器装配。
 *
 * @author itxinfei（心飞为你飞）
 */
public class SkywalkingConfig {

    @Bean
    public SkywalkingHttpInfoFilter httpFilter(SkywalkingApmProperties properties) {
        return new SkywalkingHttpInfoFilter(properties);
    }
}
