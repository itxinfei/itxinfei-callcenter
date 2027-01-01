package com.itxinfei.callcenter.aster.pojo.vo.call;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 呼叫控制会话快照。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "呼叫控制会话")
public class CallControlCallVO {

    @Schema(description = "呼叫ID，点击外呼接口返回，后续挂断与事件关联都使用它")
    private String callId;

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "坐席工号")
    private String seatNo;

    @Schema(description = "坐席姓名")
    private String seatName;

    @Schema(description = "坐席逻辑分机号")
    private String extension;

    @Schema(description = "实际使用的坐席端点 ID")
    private String agentEndpoint;

    @Schema(description = "坐席终端类型 web/udp")
    private String device;

    @Schema(description = "坐席通道名，Originate 响应后回填")
    private String agentChannel;

    @Schema(description = "被叫号码")
    private String target;

    @Schema(description = "被叫通道名，DialBegin 后回填")
    private String targetChannel;

    @Schema(description = "Asterisk linkedId")
    private String linkedId;

    @Schema(description = "状态：ORIGINATING/RINGING/ANSWERED/HOLD/HUNGUP/FAILED/TRANSFERRED")
    private String status;

    @Schema(description = "最近一次状态说明")
    private String detail;

    @Schema(description = "是否处于保持中")
    private Boolean held;

    @Schema(description = "保持开始时间")
    private LocalDateTime heldAt;

    @Schema(description = "当前监听模式：listen/whisper/barge，未监听为空")
    private String monitorMode;

    /**
     * 监听腿通道名：ChanSpy 腿不会随目标通话结束自动退出（实测源腿销毁后仍长期 Up），
     * 由服务端在通话收尾/换模式时显式回收。仅内部使用，不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String spyChannel;

    /**
     * 盲转后产生的新通道（客户腿 Redirect 进 from-internal 后由 dialplan Dial 出来的对端腿）。
     * 它既不是 agent 腿也不是 target 腿，不登记就会在转接完成后长期在线。
     * 仅内部回收使用，不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String transferredChannel;

    @Schema(description = "咨询转或三方会议的第三方号码")
    private String thirdTarget;

    @Schema(description = "第三方通道；发起后应立刻回填，用于完成/取消/结束")
    private String thirdChannel;

    @Schema(description = "临时会议房间名")
    private String room;

    @Schema(description = "第三方是否已经真正进入会议房间")
    private Boolean thirdJoined;

    /**
     * 内部去重标记：Local ;1/;2 与 PJSIP 腿可能各来一条 DialEnd，
     * 只对前端发一次 THIRD_ANSWERED。不参与 API 序列化。
     */
    @JsonIgnore
    private Boolean thirdAnswerNotified;

    @Schema(description = "咨询/会议阶段的说明，例如被咨询方已接听")
    private String consultDetail;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "接通时间")
    private LocalDateTime answeredAt;

    @Schema(description = "结束时间")
    private LocalDateTime endedAt;

    /**
     * 租户编码：仅用于服务端落库（call_info 表级租户隔离），不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String tenantCode;

    /**
     * 最后挂断方：agent=坐席 user=客户/第三方；仅用于落库，不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String closedBy;

    /**
     * 录音标识：Asterisk MixMonitor 文件名与回传 recordId（形如 24 位 hex）。
     * call_info.file_id 先写占位值，回传成功后由 saveFile 换成真实文件 ID；不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String fileId;

    /**
     * Asterisk 挂断原因（cause 码与文本），仅用于落库，不参与 API/SSE 序列化。
     */
    @JsonIgnore
    private String hangupCauseText;
}
