package com.itxinfei.callcenter.platform.util;


/**
 * 异常工具
 *
 * @author itxinfei（心飞为你飞）
 **/
public class ExceptionUtil extends cn.hutool.core.exceptions.ExceptionUtil {

    /**
     * 堆栈转为完整字符串.<br/>
     * 不限制输出长度
     *
     * @param ex 异常
     * @return 返回的堆栈信息
     */
    public static String getStackTraceAsString(Throwable ex) {
        return stacktraceToString(ex,-1);
    }
}
