package com.itxinfei.callcenter.aster.utils;

import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 号码脱敏。
 *
 * <p>口径只有一条：坐席屏幕上默认看到 {@code 138****1234}，全号只在有权限的详情页出现。
 * 这样截图、投屏、远程协助时客户号码不会整串泄露，坐席照样能认出来电的是谁。</p>
 *
 * <p>长度不足的号码不做"看起来像脱敏"的假处理，直接按可用位数收缩，避免出现
 * 前三位和后四位重叠的怪字符串。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class PhoneMasker {

    private static final String STAR = "****";

    private PhoneMasker() {
    }

    /**
     * 按权限决定号码是否脱敏：{@code plain=true} 返回原值（有明文权限），否则打码。
     *
     * <p>分页/详情/导出统一走这里，避免各处各写一遍 if。</p>
     */
    public static String maskUnless(String phone, boolean plain) {
        return plain ? Fc.toStr(phone, "") : mask(phone);
    }

    /**
     * 手机号/座机脱敏：保留前 3 位与后 4 位，中间用四个星号。
     */
    public static String mask(String phone) {
        if (Fc.isBlank(phone)) {
            return "";
        }
        String value = phone.trim();
        if (value.length() >= 8) {
            return value.substring(0, 3) + STAR + value.substring(value.length() - 4);
        }
        if (value.length() >= 5) {
            return value.substring(0, 1) + "***" + value.substring(value.length() - 1);
        }
        return "***";
    }
}
