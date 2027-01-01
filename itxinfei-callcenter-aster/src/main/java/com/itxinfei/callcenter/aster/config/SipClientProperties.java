package com.itxinfei.callcenter.aster.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 下发给第三方客户端 / H5 的 SIP 接入地址。
 * <p>
 * 默认值面向当前测试环境；生产通过 Nacos 覆盖成域名和正式 wss 端口。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties(prefix = "asterisk.client")
public class SipClientProperties {

    /**
     * SIP 服务器地址，默认取 Asterisk 主机
     */
    private String host = "192.168.20.88";

    /**
     * SIP 域，空则回落到 host
     */
    private String domain;

    /**
     * 标准 SIP UDP 端口
     */
    private Integer udpPort = 5060;

    /**
     * 内网 WebSocket 地址，仅联调
     */
    private String wsUrl;

    /**
     * 生产 WebSocket Secure 地址
     */
    private String wssUrl;

    /**
     * 是否开启 WebRTC 接入
     */
    private Boolean webrtcEnabled = Boolean.TRUE;

    /**
     * WebRTC 端点使用的传输
     */
    private String webTransport = "transport-wss";

    /**
     * ICE 服务器，内网可空；公网部署建议配 stun/turn
     */
    private List<String> iceServers = new ArrayList<>();

    public String resolveDomain() {
        return domain == null || domain.isBlank() ? host : domain;
    }

    public String resolveWsUrl() {
        return wsUrl == null || wsUrl.isBlank() ? "ws://" + host + ":8092/ws" : wsUrl;
    }

    public String resolveWssUrl() {
        return wssUrl == null || wssUrl.isBlank() ? "wss://" + host + ":8093/ws" : wssUrl;
    }
}
