package com.itxinfei.callcenter.platform.config;

import com.itxinfei.callcenter.platform.jackson.DateJacksonConverter;
import com.itxinfei.callcenter.platform.jackson.DateTimePatternModule;
import com.itxinfei.callcenter.platform.jackson.Long2StringJacksonConverter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.boot.servlet.filter.OrderedCharacterEncodingFilter;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.module.SimpleModule;

import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JSON 与编码配置：统一日期格式、Long 精度保护、未知字段容忍。
 *
 * <p>Boot 4 的 HTTP JSON 走 Jackson 3：这里通过 {@link JsonMapperBuilderCustomizer}
 * 定制自动配置的 JsonMapper（Long→字符串、日期时间格式、容错开关），
 * 不再自建 Jackson 2 的 ObjectMapper 与消息转换器。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@AutoConfiguration
public class CallcenterJacksonConfig {

    @Bean
    public OrderedCharacterEncodingFilter characterEncodingFilter() {
        OrderedCharacterEncodingFilter filter = new OrderedCharacterEncodingFilter();
        filter.setEncoding(StandardCharsets.UTF_8.name());
        filter.setForceEncoding(true);
        filter.setOrder(Integer.MIN_VALUE + 8);
        return filter;
    }

    @Bean
    public DateJacksonConverter dateJacksonConverter() {
        return new DateJacksonConverter();
    }

    @Bean
    public Long2StringJacksonConverter long2StringJacksonConverter() {
        return new Long2StringJacksonConverter();
    }

    /**
     * HTTP JSON 全局 mapper 定制（Jackson 3 builder）：
     * 未知字段容忍、空 bean 不失败、缩进输出、日期时间自定义格式、Date 反序列化、
     * 长整型（flexId 等 18 位 ID）达阈值转字符串下发，避免前端 JSON.parse 丢精度导致删除/详情带错 ID。
     */
    @Bean
    public JsonMapperBuilderCustomizer callcenterJackson3Customizer(DateJacksonConverter dateConverter,
                                                               Long2StringJacksonConverter long2StringConverter) {
        return builder -> builder
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
                .enable(SerializationFeature.INDENT_OUTPUT)
                .addModule(DateTimePatternModule.create())
                .addModule(new SimpleModule("callcenterLongToString")
                        .addSerializer(Long.class, long2StringConverter)
                        .addSerializer(long.class, long2StringConverter))
                .addModule(new SimpleModule("callcenterDateDeserialize")
                        .addDeserializer(Date.class, dateConverter));
    }
}
