package com.itxinfei.callcenter.aster.constants;

import cn.hutool.core.util.ArrayUtil;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 人工坐席状态
 *
 * @author itxinfei（心飞为你飞）
 */
@AllArgsConstructor
@Getter
public enum SeatStatusEnum {

    OFFLINE(0, "离线"),
    IDLE(1, "空闲"),
    BUSY(2, "通话中"),
    REST(3, "小休"),
    AFTER_CALL(4, "话后处理");

    @EnumValue
    @JsonValue
    private final Integer value;

    private final String name;

    public static SeatStatusEnum valueOf(Integer value) {
        return ArrayUtil.firstMatch(item -> item.getValue().equals(value), SeatStatusEnum.values());
    }
}
