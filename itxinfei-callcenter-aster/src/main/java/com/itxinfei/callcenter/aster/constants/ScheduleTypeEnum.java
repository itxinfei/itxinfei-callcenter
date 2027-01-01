package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 日程类型
 *
 * @author itxinfei（心飞为你飞）
 */
public enum ScheduleTypeEnum {

    FIXED(0, "指定时间"),
    RELATIVE(1, "相对时间");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    ScheduleTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static ScheduleTypeEnum of(Integer value) {
        if (value == null) {
            return RELATIVE;
        }
        for (ScheduleTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return RELATIVE;
    }
}
