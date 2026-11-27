package com.qidiangk.xfhj.aster.service.line;

import java.util.regex.Pattern;

/**
 * 线路供应层的公共入参规则。
 * <p>
 * 号码校验和“未显式关闭干跑”这两条规则被 mock/api 以及管理端共用。以前每个类各写一份
 * 正则和文案，改一处就会漏一处；这里统一成唯一来源。
 *
 * @author 心飞
 */
public final class LineSupport {

    /**
     * 号码类标识的统一规则说明，拼接错误文案时使用。
     */
    public static final String NUMBER_RULE = "只允许数字、*、#、+，长度 2-32";

    private static final Pattern NUMBER = Pattern.compile("[0-9*#+]{2,32}");

    private LineSupport() {
    }

    /**
     * 去空白；空白串返回 null，避免“传了空字符串”被当成有效值。
     */
    public static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * 是否是合法号码/号码类标识。
     */
    public static boolean isNumber(String value) {
        return value != null && NUMBER.matcher(value).matches();
    }

    /**
     * 是否处于干跑。未显式传 false 一律按干跑处理，避免默认产生真实副作用。
     */
    public static boolean dryRun(Boolean value) {
        return value == null || Boolean.TRUE.equals(value);
    }
}
