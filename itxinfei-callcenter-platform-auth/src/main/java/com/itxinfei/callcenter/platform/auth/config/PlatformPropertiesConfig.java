package com.itxinfei.callcenter.platform.auth.config;

import com.itxinfei.callcenter.platform.auth.properties.JwtSecretProperties;
import com.itxinfei.callcenter.platform.deploy.property.XfhjProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 平台侧配置属性注册：把 platform XfhjProperties 绑定到 itxinfei-callcenter.* 配置。
 *
 * @author mr.g
 */
@Configuration
@EnableConfigurationProperties({XfhjProperties.class, JwtSecretProperties.class})
public class PlatformPropertiesConfig {
}
