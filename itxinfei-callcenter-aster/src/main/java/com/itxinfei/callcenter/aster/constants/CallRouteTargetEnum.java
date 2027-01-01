package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 路由目标类型
 *
 * @author itxinfei（心飞为你飞）
 */
public enum CallRouteTargetEnum {

    SEAT(1, "坐席"),
    OUTBOUND(2, "外呼中继"),
    SIP(3, "SIP 地址"),
    SKILL_GROUP(4, "技能组"),
    VOICE(5, "放音"),
    IVR(6, "IVR 流程");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    CallRouteTargetEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static CallRouteTargetEnum of(Integer value) {
        if (value == null) {
            return SKILL_GROUP;
        }
        for (CallRouteTargetEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return SKILL_GROUP;
    }
}
