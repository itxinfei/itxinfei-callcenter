package com.itxinfei.callcenter.platform.exception.config;

import com.itxinfei.callcenter.platform.exception.client.JdbcLogClient;
import com.itxinfei.callcenter.platform.exception.client.LogClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

/**
 * BOOT 模式操作日志落库守卫（对应 docs/64 §87 V-DNC-LOG-01 的修复）。
 *
 * <p>回归目标：{@code LogClient} 必须能装出来。修复前 {@code @ConditionalOnBean(JdbcTemplate)}
 * 在自动配置阶段求值、早于 {@code JdbcTemplateAutoConfiguration}，条件误判为缺失，
 * 导致监听器拿不到客户端、操作日志只进审计文件不落库（实测 WARN「未发现LogClient实现类」）。
 *
 * <p>两个口径都钉住：① 容器里有 JdbcTemplate 时直接复用；② 只有 DataSource 时兜底新建，
 * 不允许因为条件求值顺序而漏装。
 */
class JdbcLogClientConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    CallcenterLogConfig.JdbcLogClientConfiguration.class));

    @Test
    void logClientIsCreatedWhenJdbcTemplateBeanExists() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(mock(DataSource.class));
        runner.withBean(JdbcTemplate.class, () -> jdbcTemplate)
                .run(context -> {
                    LogClient logClient = context.getBean(LogClient.class);
                    assertInstanceOf(JdbcLogClient.class, logClient,
                            "BOOT 模式应装配 JdbcLogClient");
                });
    }

    @Test
    void logClientStillCreatedWithOnlyDataSource() {
        // 刻意不导入 JdbcTemplateAutoConfiguration：否则 DataSource 会自动派生出 JdbcTemplate，
        // 「只有 DataSource」这条兜底路径就测不到。
        runner.withBean(DataSource.class, () -> mock(DataSource.class))
                .run(context -> {
                    LogClient logClient = context.getBean(LogClient.class);
                    assertInstanceOf(JdbcLogClient.class, logClient,
                            "只有 DataSource 时也必须能装配 LogClient（自动配置条件求值顺序不得导致漏装）");
                });
    }
}
