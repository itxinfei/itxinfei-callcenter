package com.itxinfei.callcenter.aster.pojo.vo.call;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 呼叫控制事件。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "呼叫控制事件")
public class CallControlEventVO {

    @Schema(description = "事件序号，客户端用 afterId 增量拉取")
    private Long id;

    @Schema(description = "呼叫ID")
    private String callId;

    @Schema(description = "事件类型：ORIGINATE_SENT/ORIGINATE_RESPONSE/RINGING/ANSWERED/HUNGUP/FAILED")
    private String type;

    @Schema(description = "事件发生后的呼叫状态")
    private String status;

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "坐席通道")
    private String agentChannel;

    @Schema(description = "被叫号码")
    private String target;

    @Schema(description = "被叫通道")
    private String targetChannel;

    @Schema(description = "Asterisk linkedId")
    private String linkedId;

    @Schema(description = "事件说明，例如 Originate 失败原因、挂机 cause")
    private String detail;

    @Schema(description = "事件时间")
    private LocalDateTime timestamp;

    /**
     * 租户编码：仅用于服务端按令牌租户过滤（事件队列与 SSE 推送），不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String tenantCode;
}
