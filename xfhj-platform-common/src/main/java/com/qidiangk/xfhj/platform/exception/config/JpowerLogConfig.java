package com.qidiangk.xfhj.platform.exception.config;

import feign.Feign;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import com.qidiangk.xfhj.platform.deploy.property.XfhjProperties;
import com.qidiangk.xfhj.platform.exception.aspectj.OperateLogAspect;
import com.qidiangk.xfhj.platform.exception.client.FeignLogClient;
import com.qidiangk.xfhj.platform.exception.client.JdbcLogClient;
import com.qidiangk.xfhj.platform.exception.client.LogClient;
import com.qidiangk.xfhj.platform.exception.feign.LogTraceClient;
import com.qidiangk.xfhj.platform.exception.listener.ErrorLogListener;
import com.qidiangk.xfhj.platform.exception.listener.OperateLogListener;
import com.qidiangk.xfhj.platform.feign.config.DynamicFeignConfig;
import com.qidiangk.xfhj.platform.util.user.UserConfig;

/**
 * 日志工具配置
 *
 * @Author mr.g
 * @Date 2021/5/1 0001 0:16
 */
@AutoConfiguration
@ConditionalOnWebApplication
public class JpowerLogConfig {

    @Bean
    public OperateLogAspect apiLogAspect(@Autowired(required = false) UserConfig userConfig) {
        return new OperateLogAspect(userConfig);
    }

    @Bean
    public OperateLogListener operateLogListener(XfhjProperties XfhjProperties, @Autowired(required = false) LogClient logClient) {
        return new OperateLogListener(XfhjProperties, logClient);
    }

    @Bean
    public ErrorLogListener errorLogListener(XfhjProperties XfhjProperties, @Autowired(required = false) LogClient logClient) {
        return new ErrorLogListener(XfhjProperties, logClient);
    }

    @AutoConfiguration
    @ConditionalOnClass({DynamicFeignConfig.class, Feign.class})
    @ConditionalOnMissingBean(LogClient.class)
    @EnableFeignClients(clients = LogTraceClient.class)
    @ConditionalOnProperty(prefix = "jpower", name = "server", havingValue = "CLOUD")
    public static class FeignLogClientConfiguration {

        @Bean
        public LogClient logClient(LogTraceClient logTraceClient) {
            return new FeignLogClient(logTraceClient);
        }

    }

    @AutoConfiguration
    @ConditionalOnMissingBean(LogClient.class)
    @ConditionalOnClass(JdbcTemplate.class)
    @ConditionalOnBean(JdbcTemplate.class)
    @ConditionalOnProperty(prefix = "jpower", name = "server", havingValue = "BOOT", matchIfMissing = true)
    public static class JdbcLogClientConfiguration {

        @Bean
        public LogClient logClient(JdbcTemplate jdbcTemplate) {
            return new JdbcLogClient(jdbcTemplate);
        }

    }

}

