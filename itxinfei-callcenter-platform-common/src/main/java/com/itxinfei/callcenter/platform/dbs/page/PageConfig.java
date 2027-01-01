package com.itxinfei.callcenter.platform.dbs.page;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.platform.dbs.config.properties.MybatisProperties;

/**
 * 分页过滤器注册
 * <p>
 * 分页过滤器注册并装配 platform 版
 * {@link PageFilter}。
 *
 * @author itxinfei（心飞为你飞）
 */
@AutoConfiguration
public class PageConfig {

    @Bean
    public PageFilter pageFilter(MybatisProperties mybatisProperties) {
        return new PageFilter(mybatisProperties.getPage());
    }
}
