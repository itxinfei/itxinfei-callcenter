package com.itxinfei.callcenter.aster.utils;

import java.util.regex.Pattern;

/**
 * 电话号码工具：归一化与掩码。
 * <p>外呼名单、预测任务号码池、坐席手动外呼的号码来源不一（带空格/横线/括号/+86 前缀），
 * 比对前统一走 {@link #normalize(String)}，避免「同一个号码两种写法」漏判。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class PhoneUtils {

    private static final Pattern NON_DIGIT = Pattern.compile("\\D");

    private PhoneUtils() {
    }

    /**
     * 只保留数字；13 位且以 86 开头时剥掉国码前缀（与名单录入口径一致）。
     *
     * @param phone 原始号码，可为 null
     * @return 归一化后的纯数字；入参为 null 返回 null
     */
    public static String normalize(String phone) {
        if (phone == null) {
            return null;
        }
        String digits = NON_DIGIT.matcher(phone.trim()).replaceAll("");
        if (digits.length() == 13 && digits.startsWith("86")) {
            digits = digits.substring(2);
        }
        return digits;
    }

    /**
     * 掩码：保留前 3 后 4，中间打星。不足 7 位原样返回——拦截记录入库用它，
     * 与 CDR 导出口径保持一致，日志里不出现完整号码。
     */
    public static String mask(String phone) {
        String normalized = normalize(phone);
        if (normalized == null || normalized.length() < 7) {
            return normalized;
        }
        return normalized.substring(0, 3) + "****" + normalized.substring(normalized.length() - 4);
    }
}
