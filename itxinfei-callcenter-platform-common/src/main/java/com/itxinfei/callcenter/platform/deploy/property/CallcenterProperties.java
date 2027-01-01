package com.itxinfei.callcenter.platform.deploy.property;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 部署属性：描述应用名、环境、本机信息与端口，启动时注入为 itxinfei-callcenter.* 属性。
 * <p>
 * 配置前缀为 {@code itxinfei-callcenter}（application.yml 中 itxinfei-callcenter.server / itxinfei-callcenter.env），承载类已由平台自有实现承接。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter")
public class CallcenterProperties {

    private String env;

    /** 单体/微服务形态，决定 client 信息走本地库还是远程接口 */
    private Server server;

    private String applicationName;

    private Boolean isLocal;

    private String version;

    private String hostName;

    private String ip;

    private Integer port;

    private String mainPackages;

    public enum Server {
        CLOUD, BOOT
    }
}
