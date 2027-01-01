package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 中继对接方式
 *
 * @author itxinfei（心飞为你飞）
 */
public enum TrunkConnectTypeEnum {

    IP(1, "IP 对接"),
    AUTH(2, "账号认证");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    TrunkConnectTypeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static TrunkConnectTypeEnum of(Integer value) {
        if (value == null) {
            return IP;
        }
        for (TrunkConnectTypeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return IP;
    }
}
