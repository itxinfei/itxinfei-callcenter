package com.itxinfei.callcenter.platform.log.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 审计日志统一出口：logger 名固定 {@code AUDIT}，由 logback-audit.xml 单独落文件并保留 180 天。
 *
 * <p>为什么单独一个类：审计留痕属于合规口径（应用日志只留 30 天），必须保证所有写入方走同一个
 * logger，不能各写各的。此前 {@code OperateLog} 自己 new 了一个同名的 logger，新增登录审计时
 * 收口到这里，避免出现两个「都像审计」的入口。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class AuditLog {

    /** 与 itxinfei-callcenter-logback-spring.xml 中 {@code <logger name="AUDIT">} 对应 */
    public static final String LOGGER_NAME = "AUDIT";

    private static final Logger AUDIT = LoggerFactory.getLogger(LOGGER_NAME);

    private AuditLog() {
    }

    /**
     * 写一条审计记录。调用方只负责拼内容，不感知 logger 与 appender。
     *
     * @param message 审计内容，建议自带「谁 / 做了什么 / 结果」
     */
    public static void info(String message) {
        if (AUDIT.isInfoEnabled()) {
            AUDIT.info(message);
        }
    }
}
