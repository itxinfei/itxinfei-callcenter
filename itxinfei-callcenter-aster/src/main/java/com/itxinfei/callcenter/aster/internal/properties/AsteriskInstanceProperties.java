package com.itxinfei.callcenter.aster.internal.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 实时会话多实例部署属性
 * <p>用于把「哪个通道由哪个实例承载」写入 Redis，让任意实例都能转发监控查询与强制挂断到属主实例。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "asterisk.instance")
public class AsteriskInstanceProperties {

    /**
     * 本实例对外可访问的根地址（http://ip:port），供其他实例回调 /monitor 接口；
     * 为空时按本机 IP + server.port 自动推导。
     */
    private String baseUrl;

    /**
     * 实例标识覆盖值（默认 hostname:port）；多实例同机部署需显式区分。
     */
    private String instanceId;
}
