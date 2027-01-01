package com.itxinfei.callcenter.platform.log.listener;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggerContextListener;
import ch.qos.logback.core.LogbackException;
import ch.qos.logback.core.spi.ContextAwareBase;
import ch.qos.logback.core.spi.LifeCycle;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Properties;

/**
 * 日志上下文启动监听：校验 elk 目标地址并写入 appName/version 供 pattern 使用。
 *
 * @author itxinfei（心飞为你飞）
 */
public class LoggerStartupListener extends ContextAwareBase
        implements LoggerContextListener, LifeCycle {

    protected boolean started = false;

    @Override
    public boolean isResetResistant() {
        return false;
    }

    @Override
    public void onStart(LoggerContext context) {
    }

    @Override
    public void onReset(LoggerContext context) {
    }

    @Override
    public void onStop(LoggerContext context) {
    }

    @Override
    public void onLevelChange(Logger logger, Level level) {
    }

    @Override
    public void start() {
        if (started) {
            return;
        }
        var context = getContext();
        if (cn.hutool.core.util.StrUtil.contains(context.getProperty("mode"), "elk")
                && Fc.isBlank(context.getProperty("log.elk.destination"))) {
            throw new LogbackException("itxinfei-callcenter.log.elk.destination 不能为空");
        }
        Properties properties = System.getProperties();
        context.putProperty("version", "1.0.9");
        context.putProperty("appName", properties.getProperty("itxinfei-callcenter.applicationName"));
        started = true;
    }

    @Override
    public void stop() {
        started = false;
    }

    @Override
    public boolean isStarted() {
        return started;
    }
}
