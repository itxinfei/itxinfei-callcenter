package com.itxinfei.callcenter.aster.pojo.vo.seat;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 坐席工作台看板：当前租户的坐席在岗状态、今日话务量与技能组队列人数。
 * <p>只读快照，前端按 15–30 秒轮询；真正的实时事件流后续接 WebSocket。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SeatWorkbenchVO {

    @Schema(description = "汇总")
    private Summary summary = new Summary();

    @Schema(description = "坐席列表")
    private List<SeatRow> seats = new ArrayList<>();

    @Schema(description = "技能组队列")
    private List<QueueRow> queues = new ArrayList<>();

    @Data
    public static class Summary {
        private int total;
        private int online;
        @Schema(description = "分机设备已注册的坐席数")
        private int devicesOnline;
        private int idle;
        private int busy;
        private int rest;
        private int afterCall;
    }

    @Data
    public static class SeatRow {
        private Long id;
        private String seatNo;
        private String name;
        private String extension;
        @Schema(description = "绑定的系统用户ID，用于主管分机自动映射")
        private Long userId;
        @Schema(description = "0 离线 1 空闲 2 通话中 3 小休 4 话后处理")
        private Integer status;
        private String statusName;
        @Schema(description = "分机设备是否已注册在 Asterisk（与 status 是两个概念）")
        private Boolean registered;
        @Schema(description = "注册客户端标识，例如 MicroSIP/3.23.6")
        private String registerUserAgent;
        @Schema(description = "所属技能组名称")
        private List<String> queues = new ArrayList<>();
        @Schema(description = "今日通话总量")
        private long todayCalls;
        @Schema(description = "今日已接听")
        private long todayAnswered;
        @Schema(description = "今日通话总时长（秒）")
        private long todayTalkSeconds;
        @Schema(description = "今日接通率 0-100")
        private double todayAnswerRate;
    }

    @Data
    public static class QueueRow {
        private Long skillId;
        private String queueName;
        private String showName;
        @Schema(description = "队列成员数")
        private int members;
        @Schema(description = "暂停中成员数")
        private int paused;
        @Schema(description = "可接听成员数")
        private int available;
    }
}
