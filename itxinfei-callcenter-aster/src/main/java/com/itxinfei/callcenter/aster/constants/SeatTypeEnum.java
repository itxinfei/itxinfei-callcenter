package com.itxinfei.callcenter.aster.constants;

import cn.hutool.core.util.ArrayUtil;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 坐席类型
 *
 * @author itxinfei（心飞为你飞）
 */
@AllArgsConstructor
@Getter
public enum SeatTypeEnum {

    MANUAL(1, "人工坐席"),
    MOBILE(2, "手机坐席"),
    WEB(3, "网页坐席");

    @EnumValue
    @JsonValue
    private final Integer value;

    private final String name;

    public static SeatTypeEnum valueOf(Integer value) {
        return ArrayUtil.firstMatch(item -> item.getValue().equals(value), SeatTypeEnum.values());
    }
}
