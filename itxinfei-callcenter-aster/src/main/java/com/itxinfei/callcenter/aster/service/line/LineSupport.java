package com.itxinfei.callcenter.aster.service.line;

import cn.hutool.core.util.StrUtil;

/**
 * 线路供应层的公共入参处理。
 * <p>
 * 这里只放“空值归一”和“未显式关闭干跑”两条规则；号码格式属于全局业务规则，
 * 统一由 {@link com.itxinfei.callcenter.aster.utils.NumberRules} 维护，避免线路层再造一套。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class LineSupport {

    private LineSupport() {
    }

    /**
     * 去空白；空白串返回 null，避免“传了空字符串”被当成有效值。
     */
    public static String trimToNull(String value) {
        return StrUtil.trimToNull(value);
    }

    /**
     * 是否处于干跑。未显式传 false 一律按干跑处理，避免默认产生真实副作用。
     */
    public static boolean dryRun(Boolean value) {
        return value == null || Boolean.TRUE.equals(value);
    }
}
