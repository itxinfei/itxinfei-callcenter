package com.qidiangk.xfhj.platform.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.qidiangk.xfhj.platform.util.DateUtil;
import com.qidiangk.xfhj.platform.util.Fc;

import java.io.IOException;
import java.util.Date;

/**
 * Date 反序列化：优先按时间戳解析，失败再按日期字符串解析。
 *
 * @author mr.g
 */
public class DateJacksonConverter extends JsonDeserializer<Date> {

    @Override
    public Date deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        Date date = null;
        String text = p.getText();
        if (Fc.isNotBlank(text)) {
            try {
                long timestamp = Long.valueOf(text.trim()).longValue();
                date = new Date(timestamp);
            } catch (NumberFormatException e) {
                date = DateUtil.parse(text);
            }
        }
        return date;
    }

    @Override
    public Class<?> handledType() {
        return Date.class;
    }
}
