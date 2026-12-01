package com.qidiangk.xfhj.platform.log.config;

import com.qidiangk.xfhj.platform.log.apm.SkywalkingApmProperties;
import com.qidiangk.xfhj.platform.log.apm.SkywalkingHttpInfoFilter;
import org.springframework.context.annotation.Bean;

/**
 * Skywalking APM 过滤器装配。
 *
 * @author mr.g
 */
public class SkywalkingConfig {

    @Bean
    public SkywalkingHttpInfoFilter httpFilter(SkywalkingApmProperties properties) {
        return new SkywalkingHttpInfoFilter(properties);
    }
}
