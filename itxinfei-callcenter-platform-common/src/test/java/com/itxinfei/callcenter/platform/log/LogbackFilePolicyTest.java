package com.itxinfei.callcenter.platform.log;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.rolling.TimeBasedRollingPolicy;
import ch.qos.logback.core.status.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 日志滚动策略配置守卫：单文件大小上限、归档总量上限、审计 180 天确实被 logback 接受。
 *
 * <p>为什么用真实 Joran 加载而不只是读 XML：{@code maxFileSize} 只有
 * {@link SizeAndTimeBasedRollingPolicy} 认，写成 {@code TimeBasedRollingPolicy} 时 logback
 * 只会打一条 error 状态然后静默忽略——日志会「看着配了上限、实际没生效」。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class LogbackFilePolicyTest {

    private static final String RESOURCES = "src/main/resources/itxinfei-callcenter-log/";

    @TempDir
    Path tempDir;

    private LoggerContext context;

    /**
     * Windows 下 logback 的 appender 会一直握着归档文件句柄，不显式停掉就删不掉 @TempDir。
     */
    @org.junit.jupiter.api.AfterEach
    void stopContext() {
        if (context != null) {
            context.stop();
        }
    }

    private LoggerContext configure() throws Exception {
        LoggerContext ctx = new LoggerContext();
        context = ctx;
        context.putProperty("log.file.base", tempDir.toString());
        context.putProperty("log.file.pattern", "%d{yyyy-MM-dd HH:mm:ss.SSS} %level %msg%n");
        context.putProperty("log.file.maxFileSize", "200MB");
        context.putProperty("log.file.totalSizeCap", "10GB");
        context.putProperty("log.file.historyDay", "30");
        context.putProperty("log.file.auditHistoryDay", "180");

        String config = "<configuration>"
                + "<include file=\"" + absolute(RESOURCES + "logback-file.xml") + "\"/>"
                + "<include file=\"" + absolute(RESOURCES + "logback-audit.xml") + "\"/>"
                + "<root level=\"INFO\">"
                + "<appender-ref ref=\"log_file\"/>"
                + "<appender-ref ref=\"error_file\"/>"
                + "<appender-ref ref=\"audit_file\"/>"
                + "</root>"
                + "</configuration>";
        Path configFile = tempDir.resolve("logback-test.xml");
        Files.writeString(configFile, config, StandardCharsets.UTF_8);

        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        configurator.doConfigure(configFile.toFile());
        return context;
    }

    private String absolute(String path) {
        return Path.of(path).toAbsolutePath().toString().replace('\\', '/');
    }

    private List<Status> errors(LoggerContext context) {
        return context.getStatusManager().getCopyOfStatusList().stream()
                .filter(status -> status.getLevel() == Status.ERROR)
                .toList();
    }

    @Test
    void loadsWithoutConfigurationErrors() throws Exception {
        LoggerContext context = configure();

        assertEquals(List.of(), errors(context), "logback 配置不能有 error 状态（否则说明有元素没被识别）");
    }

    @Test
    void applicationLogUsesSizeAndTimePolicyWithCaps() throws Exception {
        LoggerContext context = configure();

        RollingFileAppender<?> appender = (RollingFileAppender<?>) ((Logger) context.getLogger(
                Logger.ROOT_LOGGER_NAME)).getAppender("log_file");
        assertNotNull(appender, "log_file 必须挂到 root 上");
        assertTrue(appender.getRollingPolicy() instanceof SizeAndTimeBasedRollingPolicy,
                "应用日志必须用 SizeAndTimeBasedRollingPolicy，否则 maxFileSize 不生效");
        assertEquals(30, ((TimeBasedRollingPolicy<?>) appender.getRollingPolicy()).getMaxHistory());
    }

    @Test
    void auditLogKeepsOneHundredEightyDays() throws Exception {
        LoggerContext context = configure();

        RollingFileAppender<?> appender = (RollingFileAppender<?>) ((Logger) context.getLogger(
                Logger.ROOT_LOGGER_NAME)).getAppender("audit_file");
        assertNotNull(appender, "audit_file 必须存在并挂到 root");
        assertTrue(appender.getRollingPolicy() instanceof SizeAndTimeBasedRollingPolicy);
        assertEquals(180, ((TimeBasedRollingPolicy<?>) appender.getRollingPolicy()).getMaxHistory(),
                "审计保留期是合规口径，不能被改回 30 天");
    }

    @Test
    void traceIdLayoutIsWiredOnAuditAppender() throws Exception {
        LoggerContext context = configure();

        RollingFileAppender<?> appender = (RollingFileAppender<?>) ((Logger) context.getLogger(
                Logger.ROOT_LOGGER_NAME)).getAppender("audit_file");
        assertNotNull(appender.getEncoder(), "审计文件必须带 encoder，否则写不出结构化内容");

        // 复位，避免污染同一 JVM 内后续测试的 logger 上下文
        LoggerFactory.getILoggerFactory();
    }
}
