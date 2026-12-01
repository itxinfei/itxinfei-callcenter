package com.qidiangk.xfhj.platform.deploy.property;

import lombok.Data;

/**
 * 部署属性：描述应用名、环境、本机信息与端口，启动时注入为 xfhj.* 属性。
 *
 * @author mr.g
 */
@Data
public class XfhjProperties {

    private String env;

    private String applicationName;

    private Boolean isLocal;

    private String version;

    private String hostName;

    private String ip;

    private Integer port;

    private String mainPackages;
}
