package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import com.itxinfei.callcenter.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 技能类型
 *
 * @author itxinfei（心飞为你飞）
 */
@Getter
@AllArgsConstructor
public enum SkillTypeEnum implements ArrayValuable<SkillTypeEnum> {

    INTERCEPTOR("INTERCEPTOR", "链路型"),
    FUNCTION("FUNCTION", "工具型");

    // 使用标准方法名
    @EnumValue
    @JsonValue
    private final String value;
    private final String name;

    @Override
    public SkillTypeEnum[] array() {
        return values();
    }
}
