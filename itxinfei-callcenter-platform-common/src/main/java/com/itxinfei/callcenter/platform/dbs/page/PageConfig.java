package com.itxinfei.callcenter.platform.dbs.page;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.platform.dbs.config.properties.MybatisProperties;

/**
 * 分页过滤器注册
 * <p>
 * 由 jpower top.jpower.core.dbs.page.PageConfig 内化而来，注册 platform 版
 * {@link PageFilter}。
 *
 * @author itxinfei
 */
@AutoConfiguration
public class PageConfig {

    @Bean
    public PageFilter pageFilter(MybatisProperties mybatisProperties) {
        return new PageFilter(mybatisProperties.getPage());
    }
}
