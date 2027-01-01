package com.itxinfei.callcenter.platform.jackson;

import com.itxinfei.callcenter.platform.util.DateUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.util.Date;

/**
 * Date 反序列化：优先按时间戳解析，失败再按日期字符串解析。
 *
 * @author itxinfei（心飞为你飞）
 */
public class DateJacksonConverter extends ValueDeserializer<Date> {

    @Override
    public Date deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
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
