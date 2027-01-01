package com.itxinfei.callcenter.platform.jackson;

import com.itxinfei.callcenter.platform.util.Fc;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Long 序列化：位数达到阈值时输出字符串，避免前端 JS 精度丢失。
 *
 * @author itxinfei（心飞为你飞）
 */
public class Long2StringJacksonConverter extends ValueSerializer<Long> {

    private static final int LONG_MAX_LENGTH = 16;

    @Override
    public void serialize(Long value, JsonGenerator gen, SerializationContext serializers) throws JacksonException {
        String text = Fc.toStr(value);
        if (text.length() >= LONG_MAX_LENGTH) {
            gen.writeString(text);
        } else {
            gen.writeNumber(value.longValue());
        }
    }
}
