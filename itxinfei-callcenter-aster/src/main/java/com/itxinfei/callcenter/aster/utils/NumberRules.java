package com.itxinfei.callcenter.aster.utils;

import java.util.regex.Pattern;

/**
 * 号码类字段的统一格式规则。
 * <p>
 * DID、号码池、中继线路号码共用「可拨号码」规则，分机号共用「2-16 位数字」规则。
 * 这些规则以前在 4 个类里各写一份，出现过字符集顺序不同、错误文案不同的问题；
 * 改这里一处即可，不要在业务类里再写本地正则。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class NumberRules {

    /**
     * 可拨号码的统一规则说明，拼接错误文案时使用。
     */
    public static final String DIAL_RULE = "只允许数字、*、#、+，长度 2-32";

    private static final Pattern DIAL = Pattern.compile("[0-9*#+]{2,32}");

    private static final Pattern EXTENSION = Pattern.compile("[0-9]{2,16}");

    private NumberRules() {
    }

    /**
     * 是否是可拨号码：只允许数字、*、#、+，长度 2-32。
     */
    public static boolean isDialable(String value) {
        return value != null && DIAL.matcher(value).matches();
    }

    /**
     * 是否是合法分机号：只允许数字，长度 2-16。
     */
    public static boolean isExtension(String value) {
        return value != null && EXTENSION.matcher(value).matches();
    }
}
