package com.itxinfei.callcenter.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 第三方 SIP 客户端 / H5 软电话的接入配置。
 * <p>
 * UDP 一套给物理话机、MicroSIP、Linphone 等标准 SIP 客户端；
 * WebRTC 一套给浏览器 H5，走 ws/wss 信令和 DTLS-SRTP 媒体。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SipClientProfileVO {

    @Schema(description = "租户内逻辑分机号")
    private String extension;

    @Schema(description = "坐席 ID")
    private Long seatId;

    @Schema(description = "坐席工号")
    private String seatNo;

    @Schema(description = "坐席姓名")
    private String seatName;

    @Schema(description = "内部互拨上下文")
    private String context;

    // ---------------- 标准 SIP / UDP ----------------

    @Schema(description = "标准 SIP 用户名，等于物理端点 ID")
    private String username;

    @Schema(description = "标准 SIP 密码")
    private String password;

    @Schema(description = "标准 SIP 端点 ID")
    private String endpointId;

    @Schema(description = "SIP 服务器地址")
    private String sipHost;

    @Schema(description = "SIP 服务器端口")
    private Integer sipPort;

    @Schema(description = "SIP 传输方式，标准客户端使用 transport-udp")
    private String sipTransport;

    // ---------------- H5 / WebRTC ----------------

    @Schema(description = "是否已开启 WebRTC 接入")
    private Boolean webrtcEnabled;

    @Schema(description = "WebRTC 端点 ID，独立于 UDP 端点，避免影响物理话机")
    private String webEndpointId;

    @Schema(description = "WebRTC SIP 用户名")
    private String webUsername;

    @Schema(description = "WebRTC SIP 密码")
    private String webPassword;

    @Schema(description = "WebRTC 传输方式")
    private String webTransport;

    @Schema(description = "内网 ws 地址，仅联调用")
    private String wsUrl;

    @Schema(description = "wss 地址，生产 H5 使用")
    private String wssUrl;

    @Schema(description = "SIP 域，H5 组 URI 用")
    private String domain;

    @Schema(description = "ICE 服务器，如 stun:stun.l.google.com:19302；内网可空")
    private List<String> iceServers = new ArrayList<>();
}
