package com.itxinfei.xfhj.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Spring Boot 4 的 Jackson 自动配置只注册了 Jackson 3（{@code tools.jackson}）的 JsonMapper，
 * 不再提供 Jackson 2（{@code com.fasterxml.jackson}）的 {@code ObjectMapper} bean。
 *
 * <p>项目与 jpower 的代码仍普遍注入 Jackson 2 的 ObjectMapper
 * （如 gateway 的 AuthFilter、aster 的各业务服务），Boot 4 下会直接启动失败
 * （No qualifying bean of type com.fasterxml.jackson.databind.ObjectMapper）。
 *
 * <p>这里补一个 Jackson 2 的 ObjectMapper，注册由 SPI 发现的模块（jsr310/jdk8 等，
 * 保证 LocalDateTime 等类型按默认规则序列化）。通过 AutoConfiguration.imports
 * 注册，凡依赖 xfhj-common 的模块自动生效。
 */
@AutoConfiguration
@ConditionalOnClass(ObjectMapper.class)
public class Jackson2Configuration {

    @Bean
    @Primary
    @ConditionalOnMissingBean(ObjectMapper.class)
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = JsonMapper.builder().build();
        mapper.registerModules(ObjectMapper.findModules());
        return mapper;
    }
}
