package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.itxinfei.callcenter.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识库触发通道
 *
 * @author itxinfei（心飞为你飞）
 */
@Getter
@AllArgsConstructor
public enum KbTriggerTypeEnum implements ArrayValuable<KbTriggerTypeEnum> {

    INTERCEPTOR("interceptor", "拦截器门控"),
    FUNCTION("function", "工具调用");

    @EnumValue
    @JsonValue
    private final String value;
    private final String name;

    @Override
    public KbTriggerTypeEnum[] array() {
        return values();
    }
}
