package com.itxinfei.callcenter.platform.util.support.mail;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 邮件配置属性，从 application.yml 中读取 itxinfei-callcenter.mail 前缀的配置
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.mail")
public class MailProperties {

    /**
     * SMTP服务器地址
     */
    private String host;

    /**
     * SMTP服务器端口
     */
    private Integer port;

    /**
     * 发件人邮箱地址
     */
    private String from;

    /**
     * 用户名（通常为邮箱地址）
     */
    private String user;

    /**
     * 密码或授权码
     */
    private String pass;

    /**
     * 是否使用SSL
     */
    private Boolean sslEnable = true;

}
