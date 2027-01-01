package com.itxinfei.callcenter.platform.dbs.tenant;

import com.mybatisflex.core.tenant.TenantFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 多租户配置
 *
 * @author itxinfei（心飞为你飞）
 * @date 2020-10-14 20:54
 */
@AutoConfiguration
// platform 不再持有自定义 MybatisFlexConfig，这里仅要求早于 mybatis-flex 官方自动配置注册 TenantFactory
@AutoConfigureBefore(name = "com.mybatisflex.spring.boot.v4.MybatisFlexAutoConfiguration")
@EnableConfigurationProperties({CallcenterTenantProperties.class})
public class TenantConfiguration {

    @Bean
    @ConditionalOnMissingBean({TenantFactory.class})
	@ConditionalOnProperty(value = {"itxinfei-callcenter.tenant.enable"}, matchIfMissing = true)
    public TenantFactory tenantHandler(CallcenterTenantProperties properties) {
        return new CallcenterTenantHandler(properties);
    }

}
