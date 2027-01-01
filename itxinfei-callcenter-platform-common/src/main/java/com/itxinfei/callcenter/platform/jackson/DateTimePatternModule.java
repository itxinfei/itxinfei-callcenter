package com.itxinfei.callcenter.platform.jackson;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * HTTP JSON 的日期时间格式模块（Jackson 3）。
 *
 * <p>把 LocalDateTime / LocalDate / LocalTime 统一为「yyyy-MM-dd HH:mm:ss」「yyyy-MM-dd」
 * 「HH:mm:ss」，与原 Jackson 2 侧 JavaTimeModule 的自定义行为保持一致；
 * Jackson 3 内置 java.time 支持默认输出 ISO 格式，这里覆盖回项目口径。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class DateTimePatternModule {

    private static final DateTimeFormatter DATETIME_PATTERN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_PATTERN = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_PATTERN = DateTimeFormatter.ofPattern("HH:mm:ss");

    private DateTimePatternModule() {
    }

    public static SimpleModule create() {
        SimpleModule module = new SimpleModule("callcenterDateTimePattern");

        module.addSerializer(LocalDateTime.class, new ValueSerializer<>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializationContext serializers) throws JacksonException {
                gen.writeString(DATETIME_PATTERN.format(value));
            }
        });
        module.addSerializer(LocalDate.class, new ValueSerializer<>() {
            @Override
            public void serialize(LocalDate value, JsonGenerator gen, SerializationContext serializers) throws JacksonException {
                gen.writeString(DATE_PATTERN.format(value));
            }
        });
        module.addSerializer(LocalTime.class, new ValueSerializer<>() {
            @Override
            public void serialize(LocalTime value, JsonGenerator gen, SerializationContext serializers) throws JacksonException {
                gen.writeString(TIME_PATTERN.format(value));
            }
        });

        module.addDeserializer(LocalDateTime.class, new ValueDeserializer<>() {
            @Override
            public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
                String text = p.getText();
                return text == null || text.isBlank() ? null : LocalDateTime.parse(text.trim(), DATETIME_PATTERN);
            }
        });
        module.addDeserializer(LocalDate.class, new ValueDeserializer<>() {
            @Override
            public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
                String text = p.getText();
                return text == null || text.isBlank() ? null : LocalDate.parse(text.trim(), DATE_PATTERN);
            }
        });
        module.addDeserializer(LocalTime.class, new ValueDeserializer<>() {
            @Override
            public LocalTime deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
                String text = p.getText();
                return text == null || text.isBlank() ? null : LocalTime.parse(text.trim(), TIME_PATTERN);
            }
        });
        return module;
    }
}
