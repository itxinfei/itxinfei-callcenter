package com.itxinfei.callcenter.aster.internal.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "asterisk.agi")
@Data
public class AsteriskAgiProperties {

    /**
     * AGI 端口号
     */
    private Integer port;
    /**
     * 线程池大小
     */
    private Integer poolSize;
    /**
     * 最大线程池
     */
    private Integer maxPoolSize;
    /**
     * 监听端口偏移量：同机多实例部署时按实例序号错开（实例 N 用 port + N*portOffset）。
     * <p>默认 0 = 单实例；dialplan 里 {@code exten => ...,AGI(agi://<host>:<listenPort>/...)}
     * 必须指向该实例实际监听端口，否则呼叫进不来。</p>
     */
    private int portOffset = 0;

    /**
     * 实际监听端口 = {@code port + portOffset}；dialplan 侧 FastAGI 地址必须与此一致。
     */
    public int getListenPort() {
        return (port == null ? 0 : port) + portOffset;
    }

}

