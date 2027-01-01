package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 语音文件用途
 *
 * @author itxinfei（心飞为你飞）
 */
public enum VoicePurposeEnum {

    GENERAL(0, "通用"),
    QUEUE(1, "排队音"),
    TRANSFER(2, "转坐席音"),
    IVR(3, "IVR 放音"),
    /** 合规告知音：接通后、放话术前播一次，按租户设置开关 */
    NOTICE(4, "合规告知音");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    VoicePurposeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public static VoicePurposeEnum of(Integer value) {
        if (value == null) {
            return GENERAL;
        }
        for (VoicePurposeEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return GENERAL;
    }
}
