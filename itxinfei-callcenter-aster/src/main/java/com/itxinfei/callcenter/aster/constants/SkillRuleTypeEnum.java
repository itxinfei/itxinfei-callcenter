package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.itxinfei.callcenter.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2026/9/1 21:30
 * @description
 */
@Getter
@AllArgsConstructor
public enum SkillRuleTypeEnum implements ArrayValuable<SkillRuleTypeEnum> {

    MODEL("MODEL", "模型理解"),
    KEYWORD("KEYWORD", "关键词"),
    ROUND("ROUND", "交互轮次"),
    DURATION("DURATION", "通话时长"),
    TIME("TIME", "当前时间"),
    VARIABLE("VARIABLE", "变量判断");

    @EnumValue
    @JsonValue
    private final String value;
    private final String name;

    @Override
    public SkillRuleTypeEnum[] array() {
        return values();
    }
}
