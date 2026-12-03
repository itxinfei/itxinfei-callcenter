package com.itxinfei.xfhj.platform.deploy.property;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 部署属性：描述应用名、环境、本机信息与端口，启动时注入为 xfhj.* 属性。
 * <p>
 * 配置前缀沿用 {@code jpower}（application.yml 现有 jpower.server / jpower.env），
 * 只是承载类从底座换成了平台自有实现。
 *
 * @author mr.g
 */
@Data
@ConfigurationProperties(prefix = "jpower")
public class XfhjProperties {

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
