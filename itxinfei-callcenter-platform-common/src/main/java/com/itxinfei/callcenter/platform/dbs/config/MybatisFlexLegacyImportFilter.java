package com.itxinfei.callcenter.platform.dbs.config;

import org.springframework.boot.autoconfigure.AutoConfigurationImportFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationMetadata;

import java.util.Set;

/**
 * mybatis-flex 旧版自动配置过滤器
 * <p>
 * mybatis-flex-spring-boot4-starter 仍传递携带 spring-boot3 版 starter，其 jar 内的
 * AutoConfiguration.imports 会注册编译于 Boot 3.x 的旧自动配置类；这些类在 Boot 4 下
 * 因引用已挪包的 DataSourceAutoConfiguration / DataSourceProperties 而无法加载。
 * Boot 4 官方配套的 v4 自动配置（com.mybatisflex.spring.boot.v4.*）已由
 * spring-boot4-starter 自己注册，这里只需过滤三个旧类名。
 *
 * @author itxinfei（心飞为你飞）
 */
public class MybatisFlexLegacyImportFilter implements AutoConfigurationImportFilter {

    private static final Set<String> LEGACY_AUTO_CONFIGURATIONS = Set.of(
            "com.mybatisflex.spring.boot.MybatisFlexAutoConfiguration",
            "com.mybatisflex.spring.boot.MultiDataSourceAutoConfiguration",
            "com.mybatisflex.spring.boot.FlexTransactionAutoConfiguration");

    @Override
    public boolean[] match(String[] autoConfigurationClasses, AutoConfigurationMetadata metadata) {
        boolean[] match = new boolean[autoConfigurationClasses.length];
        for (int i = 0; i < autoConfigurationClasses.length; i++) {
            match[i] = autoConfigurationClasses[i] == null
                    || !LEGACY_AUTO_CONFIGURATIONS.contains(autoConfigurationClasses[i]);
        }
        return match;
    }

}

