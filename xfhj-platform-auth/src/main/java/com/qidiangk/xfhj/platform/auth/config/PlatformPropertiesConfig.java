package com.qidiangk.xfhj.platform.auth.config;

import com.qidiangk.xfhj.platform.deploy.property.JpowerProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 平台侧配置属性注册
 * <p>
 * jpower 原由 top.jpower.core.deploy 的自动配置注册其同名属性类；内化后业务已改用
 * platform 版本，这里负责把 platform JpowerProperties 绑定到 jpower.* 配置。
 *
 * @author mr.g
 */
@Configuration
@EnableConfigurationProperties(JpowerProperties.class)
public class PlatformPropertiesConfig {
}
