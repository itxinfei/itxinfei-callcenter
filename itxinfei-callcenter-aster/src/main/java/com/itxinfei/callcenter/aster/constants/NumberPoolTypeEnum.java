package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 号码池取号策略
 *
 * @author itxinfei（心飞为你飞）
 */
public enum NumberPoolTypeEnum {

    RANDOM(1, "随机"),
    ROUND_ROBIN(2, "轮询");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    NumberPoolTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static NumberPoolTypeEnum of(Integer value) {
        if (value == null) {
            return RANDOM;
        }
        for (NumberPoolTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return RANDOM;
    }
}
