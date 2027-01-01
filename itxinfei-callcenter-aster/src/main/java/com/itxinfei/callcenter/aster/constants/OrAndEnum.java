package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.itxinfei.callcenter.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author itxinfei（心飞为你飞）
 */
@Getter
@AllArgsConstructor
public enum OrAndEnum implements ArrayValuable<OrAndEnum> {

    OR("OR"),
    AND("AND");

    @EnumValue
    @JsonValue
    private final String value;

    @Override
    public OrAndEnum[] array() {
        return values();
    }
}
