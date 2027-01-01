package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 中继用途
 *
 * @author itxinfei（心飞为你飞）
 */
public enum TrunkTypeEnum {

    INBOUND(1, "呼入"),
    OUTBOUND(2, "呼出"),
    BOTH(3, "双向");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    TrunkTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static TrunkTypeEnum of(Integer value) {
        if (value == null) {
            return BOTH;
        }
        for (TrunkTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return BOTH;
    }

    /**
     * 是否允许外呼
     */
    public boolean canOutbound() {
        return this == OUTBOUND || this == BOTH;
    }

    /**
     * 是否允许呼入
     */
    public boolean canInbound() {
        return this == INBOUND || this == BOTH;
    }
}
