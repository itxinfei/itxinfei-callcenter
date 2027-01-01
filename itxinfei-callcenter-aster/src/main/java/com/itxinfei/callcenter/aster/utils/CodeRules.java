package com.itxinfei.callcenter.aster.utils;

import java.util.regex.Pattern;

/**
 * 业务编码格式的唯一来源。
 * <p>
 * 智能体技能编码、知识库编码共用“蛇形命名”：小写字母开头，仅含小写字母、数字、下划线，最长 64 位。
 * 各业务只负责自己的提示文案，格式判断不再各写一套正则。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class CodeRules {

    /**
     * 蛇形编码格式上限 64 位；业务可以在此基础上再设更严的长度上限（如技能编码 50）。
     */
    public static final int MAX_SNAKE_LENGTH = 64;

    private static final Pattern SNAKE = Pattern.compile("^[a-z][a-z0-9_]{0," + (MAX_SNAKE_LENGTH - 1) + "}$");

    private CodeRules() {
    }

    /**
     * 是否符合蛇形编码：小写字母开头，仅含小写字母、数字、下划线，长度 1-64。
     */
    public static boolean isSnake(String code) {
        return code != null && SNAKE.matcher(code).matches();
    }
}
