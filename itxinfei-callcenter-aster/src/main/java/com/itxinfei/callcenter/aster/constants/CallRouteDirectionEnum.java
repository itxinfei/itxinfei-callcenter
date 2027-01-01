package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 路由方向
 *
 * @author itxinfei（心飞为你飞）
 */
public enum CallRouteDirectionEnum {

    INBOUND(1, "呼入"),
    OUTBOUND(2, "呼出");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    CallRouteDirectionEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static CallRouteDirectionEnum of(Integer value) {
        if (value == null) {
            return INBOUND;
        }
        for (CallRouteDirectionEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return INBOUND;
    }
}
