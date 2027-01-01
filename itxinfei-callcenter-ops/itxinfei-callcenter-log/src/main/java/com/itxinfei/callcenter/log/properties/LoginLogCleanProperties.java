package com.itxinfei.callcenter.log.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 登录日志清理配置（docs/74 §4.2：审计口径 180 天）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "itxinfei-callcenter.log.login-clean")
public class LoginLogCleanProperties {

    /** 是否启用定时清理 */
    private boolean enabled = true;

    /** 保留天数，合规口径 180 */
    private int retentionDays = 180;

    /** 清理时刻（每天），错开业务高峰与其他批处理 */
    private String cron = "0 30 3 * * ?";
}
