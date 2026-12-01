package com.qidiangk.xfhj.platform.jackson;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.qidiangk.xfhj.platform.util.Fc;

import java.io.IOException;

/**
 * Long 序列化：位数达到阈值时输出字符串，避免前端 JS 精度丢失。
 *
 * @author mr.g
 */
public class Long2StringJacksonConverter extends JsonSerializer<Long> {

    private static final int LONG_MAX_LENGTH = 16;

    @Override
    public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        String text = Fc.toStr(value);
        if (text.length() >= LONG_MAX_LENGTH) {
            gen.writeString(text);
        } else {
            gen.writeNumber(value.longValue());
        }
    }
}
