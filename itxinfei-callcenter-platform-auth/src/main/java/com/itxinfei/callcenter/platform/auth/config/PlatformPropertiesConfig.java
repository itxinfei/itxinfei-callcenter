package com.itxinfei.callcenter.platform.auth.config;

import com.itxinfei.callcenter.platform.auth.properties.JwtSecretProperties;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 平台侧配置属性注册：把 platform CallcenterProperties 绑定到 itxinfei-callcenter.* 配置。
 *
 * @author itxinfei（心飞为你飞）
 */
@Configuration
@EnableConfigurationProperties({CallcenterProperties.class, JwtSecretProperties.class})
public class PlatformPropertiesConfig {
}
