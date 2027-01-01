package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 技能组全忙处理方式
 *
 * @author itxinfei（心飞为你飞）
 */
public enum FullBusyTypeEnum {

    QUEUE(0, "排队"),
    OVERFLOW(1, "溢出"),
    HANGUP(2, "挂机");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    FullBusyTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static FullBusyTypeEnum of(Integer value) {
        if (value == null) {
            return QUEUE;
        }
        for (FullBusyTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return QUEUE;
    }
}
