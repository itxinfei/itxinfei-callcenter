package com.itxinfei.callcenter.platform.exception.config;

import feign.Feign;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.exception.aspectj.OperateLogAspect;
import com.itxinfei.callcenter.platform.exception.client.FeignLogClient;
import com.itxinfei.callcenter.platform.exception.client.JdbcLogClient;
import com.itxinfei.callcenter.platform.exception.client.LogClient;
import com.itxinfei.callcenter.platform.exception.feign.LogTraceClient;
import com.itxinfei.callcenter.platform.exception.listener.ErrorLogListener;
import com.itxinfei.callcenter.platform.exception.listener.OperateLogListener;
import com.itxinfei.callcenter.platform.feign.config.DynamicFeignConfig;
import com.itxinfei.callcenter.platform.util.user.UserConfig;
import javax.sql.DataSource;

/**
 * 日志工具配置
 *
 * @Author 心飞为你飞
 * @Date 2021/5/1 0001 0:16
 */
@AutoConfiguration
@ConditionalOnWebApplication
public class CallcenterLogConfig {

    @Bean
    public OperateLogAspect apiLogAspect(@Autowired(required = false) UserConfig userConfig) {
        return new OperateLogAspect(userConfig);
    }

    @Bean
    public OperateLogListener operateLogListener(CallcenterProperties CallcenterProperties, @Autowired(required = false) LogClient logClient) {
        return new OperateLogListener(CallcenterProperties, logClient);
    }

    @Bean
    public ErrorLogListener errorLogListener(CallcenterProperties CallcenterProperties, @Autowired(required = false) LogClient logClient) {
        return new ErrorLogListener(CallcenterProperties, logClient);
    }

    @AutoConfiguration
    @ConditionalOnClass({DynamicFeignConfig.class, Feign.class})
    @ConditionalOnMissingBean(LogClient.class)
    @EnableFeignClients(clients = LogTraceClient.class)
    @ConditionalOnProperty(prefix = "itxinfei-callcenter", name = "server", havingValue = "CLOUD")
    public static class FeignLogClientConfiguration {

        @Bean
        public LogClient logClient(LogTraceClient logTraceClient) {
            return new FeignLogClient(logTraceClient);
        }

    }

    @AutoConfiguration
    @ConditionalOnMissingBean(LogClient.class)
    @ConditionalOnClass(JdbcTemplate.class)
    @ConditionalOnProperty(prefix = "itxinfei-callcenter", name = "server", havingValue = "BOOT", matchIfMissing = true)
    public static class JdbcLogClientConfiguration {

        /**
         * 这里刻意不用 @ConditionalOnBean(JdbcTemplate)：该条件在自动配置阶段求值，
         * 早于 Boot 的 JdbcTemplateAutoConfiguration 登记，会把运行期确实存在的
         * JdbcTemplate 误判为缺失，导致 LogClient 装不出来、操作日志只进审计文件不落库
         * （实测 WARN「未发现LogClient实现类」）。改用 ObjectProvider 延后解析，
         * 并保留DataSource 兜底。
         */
        @Bean
        public LogClient logClient(ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
                                   ObjectProvider<DataSource> dataSourceProvider) {
            JdbcTemplate jdbcTemplate = jdbcTemplateProvider.getIfAvailable();
            if (jdbcTemplate == null) {
                DataSource dataSource = dataSourceProvider.getIfAvailable();
                if (dataSource == null) {
                    throw new IllegalStateException("BOOT 模式写入操作日志需要 JdbcTemplate 或 DataSource");
                }
                jdbcTemplate = new JdbcTemplate(dataSource);
            }
            return new JdbcLogClient(jdbcTemplate);
        }

    }

}

