package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 外呼发起前拦截规则类型（M3 施工单 docs/74 §〇）
 *
 * @author itxinfei（心飞为你飞）
 */
public enum InterceptRuleEnum {

    DNC("DNC", "禁呼名单"),
    QUIET_PERIOD("QUIET_PERIOD", "禁呼时段"),
    BUDGET_STOP("BUDGET_STOP", "预算耗尽停呼"),
    RATE_LIMIT("RATE_LIMIT", "建连限流");

    @EnumValue
    @JsonValue
    private final String value;

    private final String label;

    InterceptRuleEnum(String value, String label) {
        this.value = value;
        this.label = label;
    }

    public String getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }
}
