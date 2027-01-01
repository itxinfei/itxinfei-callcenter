package com.itxinfei.callcenter.aster.pojo.vo.monitor;

import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 主管实时监控快照：坐席/队列状态 + 正在运行的 AI 实时会话。
 * <p>数据来自库内坐席状态与进程内 {@code RealtimeSessionRegistry}，不是 Asterisk 事件推送；
 * 前端按 10–20 秒轮询，AMI/WebSocket 推送后续再补。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "实时监控快照")
public class RealtimeMonitorVO implements Serializable {

    @Schema(description = "生成时间")
    private String generatedAt;

    @Schema(description = "在岗汇总")
    private SeatWorkbenchVO.Summary summary = new SeatWorkbenchVO.Summary();

    @Schema(description = "坐席状态")
    private List<SeatWorkbenchVO.SeatRow> seats = new ArrayList<>();

    @Schema(description = "技能组队列")
    private List<SeatWorkbenchVO.QueueRow> queues = new ArrayList<>();

    @Schema(description = "正在运行的 AI 实时会话")
    private List<SessionRow> sessions = new ArrayList<>();

    @Schema(description = "实时会话数")
    private int sessionCount;

    @Data
    @Schema(description = "实时会话")
    public static class SessionRow implements Serializable {

        @Schema(description = "Asterisk 通道名")
        private String channel;

        @Schema(description = "智能体ID")
        private Long agentId;

        @Schema(description = "模型标识")
        private String model;

        @Schema(description = "会话阶段")
        private String phase;

        @Schema(description = "开始时间 HH:mm:ss")
        private String startedAt;

        @Schema(description = "已持续秒数")
        private long durationSeconds;

        @Schema(description = "用户最后一句话，截断到 80 字")
        private String lastUserText;
    }
}
