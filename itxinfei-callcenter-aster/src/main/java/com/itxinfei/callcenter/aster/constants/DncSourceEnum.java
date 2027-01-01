package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 禁呼名单来源
 *
 * @author itxinfei（心飞为你飞）
 */
public enum DncSourceEnum {

    MANUAL(1, "手动录入"),
    CALL_MARK(2, "通话标记拉黑"),
    IMPORT(3, "名单导入");

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    DncSourceEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }
}
