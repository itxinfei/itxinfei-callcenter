package com.qidiangk.xfhj.platform.auth.config;

import com.qidiangk.xfhj.platform.deploy.property.XfhjProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 平台侧配置属性注册：把 platform XfhjProperties 绑定到 jpower.* 配置。
 *
 * @author mr.g
 */
@Configuration
@EnableConfigurationProperties(XfhjProperties.class)
public class PlatformPropertiesConfig {
}
