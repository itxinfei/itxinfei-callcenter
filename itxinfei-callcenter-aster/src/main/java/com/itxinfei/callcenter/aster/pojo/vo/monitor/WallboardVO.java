package com.itxinfei.callcenter.aster.pojo.vo.monitor;

import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 实时大屏快照：坐席状态墙 + 技能组队列 + 今日排队/接通指标。
 *
 * <p>与 {@link RealtimeMonitorVO} 的分工：后者给主管操作台（带监听/挂断动作），
 * 本对象给只读大屏——把「排队量、接通率」这类今日累计指标一并带上，用投影/电视
 * 远距离也看得清。坐席与 AI 会话数据直接复用实时监控快照，不另起口径。</p>
 *
 * <p>今日累计的排队/接通指标来自 {@code call_queue_event}（AMI 队列进出事件），口径与 SLA 报表一致；
 * 「此刻队里还有几人、最长等多久」另由 AMI QueueStatus 定时采集（{@code QueueStatusRegistry}），
 * 采集开关关闭或 Asterisk 未连时该字段留空、页面显示「—」，不拿今日累计冒充实时。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "实时大屏快照")
public class WallboardVO implements Serializable {

    @Schema(description = "生成时间")
    private String generatedAt;

    @Schema(description = "在岗汇总")
    private SeatWorkbenchVO.Summary summary = new SeatWorkbenchVO.Summary();

    @Schema(description = "坐席状态墙")
    private List<SeatWorkbenchVO.SeatRow> seats = new ArrayList<>();

    @Schema(description = "技能组队列（含今日排队/接通指标）")
    private List<QueueBoard> queues = new ArrayList<>();

    @Schema(description = "正在运行的 AI 实时会话")
    private List<RealtimeMonitorVO.SessionRow> sessions = new ArrayList<>();

    @Schema(description = "实时会话数")
    private int sessionCount;

    @Schema(description = "今日话务指标（按 call_queue_event 口径）")
    private Today today = new Today();

    @Data
    @Schema(description = "技能组队列大屏行")
    public static class QueueBoard implements Serializable {

        @Schema(description = "技能组ID")
        private Long skillId;

        @Schema(description = "Asterisk 物理队列名")
        private String queueName;

        @Schema(description = "展示名")
        private String showName;

        @Schema(description = "队列成员数")
        private int members;

        @Schema(description = "暂停中成员数")
        private int paused;

        @Schema(description = "可接听成员数")
        private int available;

        @Schema(description = "此刻排队人数（AMI QueueStatus 实时；未采集为 null）")
        private Integer waiting;

        @Schema(description = "此刻最长等待秒数（AMI QueueStatus 实时；未采集为 null）")
        private Integer longestWaitSeconds;

        @Schema(description = "今日进线量")
        private long total;

        @Schema(description = "今日接通量")
        private long answered;

        @Schema(description = "今日放弃量")
        private long abandoned;

        @Schema(description = "今日接通率 0-100")
        private double answerRate;

        @Schema(description = "今日放弃率 0-100")
        private double abandonRate;

        @Schema(description = "今日平均等待秒数")
        private long avgWaitSeconds;

        @Schema(description = "服务水平（20 秒内接通占比）0-100")
        private double serviceLevel;
    }

    @Data
    @Schema(description = "今日话务指标")
    public static class Today implements Serializable {

        @Schema(description = "今日进线量")
        private long queueJoins;

        @Schema(description = "今日接通量")
        private long answered;

        @Schema(description = "今日放弃量")
        private long abandoned;

        @Schema(description = "今日接通率 0-100")
        private double answerRate;

        @Schema(description = "今日放弃率 0-100")
        private double abandonRate;

        @Schema(description = "接通平均等待秒数")
        private long avgWaitSeconds;

        @Schema(description = "放弃前平均等待秒数")
        private long avgAbandonSeconds;

        @Schema(description = "服务水平（20 秒内接通占比）0-100")
        private double serviceLevel;

        @Schema(description = "全队列此刻排队总人数（实时采集关闭时为 null）")
        private Integer totalWaiting;

        @Schema(description = "全队列此刻最长等待秒数（实时采集关闭时为 null）")
        private Integer longestWaitSeconds;

        @Schema(description = "实时排队数据是否已采集到（false 时排队相关字段一律「—」）")
        private boolean collected;
    }
}
