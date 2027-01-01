package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 号码类型
 *
 * @author itxinfei（心飞为你飞）
 */
public enum NumberTypeEnum {

    CALLER(1, "主叫显号"),
    CALLEE(2, "被叫显号");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    NumberTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static NumberTypeEnum of(Integer value) {
        if (value == null) {
            return CALLER;
        }
        for (NumberTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return CALLER;
    }
}
