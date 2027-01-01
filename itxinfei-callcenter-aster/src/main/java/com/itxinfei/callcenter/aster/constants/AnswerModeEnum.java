package com.itxinfei.callcenter.aster.constants;

import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;

/**
 * 坐席接听模式。
 * <p>纯手机坐席恒为 {@link #MOBILE}；分机坐席默认 {@link #EXTENSION}，绑定手机号后可切 {@link #MOBILE}。
 *
 * @author itxinfei（心飞为你飞）
 */
public enum AnswerModeEnum {

    /**
     * 分机接听（SIP 注册话机）
     */
    EXTENSION,
    /**
     * 手机接听（经绑定线路外呼至手机号）
     */
    MOBILE;

    /**
     * 宽松解析（大小写/空白容错），非法值抛业务异常。
     */
    public static AnswerModeEnum of(String mode) {
        AnswerModeEnum result = null;
        if (mode != null) {
            for (AnswerModeEnum item : values()) {
                if (item.name().equalsIgnoreCase(mode.trim())) {
                    result = item;
                    break;
                }
            }
        }
        CallcenterAssert.notNull(result, CallcenterError.Business, "接听模式不合法");
        return result;
    }
}
