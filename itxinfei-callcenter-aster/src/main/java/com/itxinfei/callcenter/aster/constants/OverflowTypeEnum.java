package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 溢出策略（全忙且配置为溢出时生效）
 *
 * @author itxinfei（心飞为你飞）
 */
public enum OverflowTypeEnum {

    HANGUP(0, "挂机"),
    IVR(1, "转 IVR"),
    SKILL_GROUP(2, "转技能组"),
    OUTBOUND(3, "转外线");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    OverflowTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static OverflowTypeEnum of(Integer value) {
        if (value == null) {
            return HANGUP;
        }
        for (OverflowTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return HANGUP;
    }
}
