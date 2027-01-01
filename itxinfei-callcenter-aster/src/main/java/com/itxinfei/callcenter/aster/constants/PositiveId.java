package com.itxinfei.callcenter.aster.constants;

import java.util.regex.Pattern;

/**
 * 正整数字符串 ID 的统一解析。
 * <p>
 * 路由目标、外呼线路、中继端点都要求“无前导零的正整数”。各写一套正则的后果是长整数溢出时
 * 一处 {@code Long.valueOf} 直接抛异常、另一处静默通过；这里保证 {@link #isValid} 为 true
 * 时 {@link #parse} 一定返回非空。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class PositiveId {

    private static final Pattern VALID = Pattern.compile("^[1-9]\\d*$");

    private PositiveId() {
    }

    /**
     * 是否是能被 Long 承载的正整数：拒绝 null、空串、0、负数、前导零和溢出值。
     */
    public static boolean isValid(String value) {
        return parse(value) != null;
    }

    /**
     * 解析正整数；非法或溢出返回 null，不抛异常。
     */
    public static Long parse(String value) {
        if (value == null || !VALID.matcher(value).matches()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
