package com.itxinfei.callcenter.platform.export.config;

import com.itxinfei.callcenter.platform.export.property.ExportProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 导入导出文件落盘配置注册（D-T13-06）
 *
 * @author itxinfei
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ExportProperties.class)
public class ExportFileConfig {
}
