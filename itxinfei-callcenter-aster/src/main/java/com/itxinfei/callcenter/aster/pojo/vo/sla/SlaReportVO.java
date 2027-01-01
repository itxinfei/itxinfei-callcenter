package com.itxinfei.callcenter.aster.pojo.vo.sla;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * SLA 报表总览：进队、接听、放弃、等待与服务水平。
 *
 * <p>数据源是 {@code call_queue_event}，按「一次进队」统计：同一通电话在同一队列里的多次事件
 * （join/answer/leave/abandon）合并成一行，只要没有 abandon 且有 leave 就算接通。
 * 一通电话被多次转接进不同队列时按队列分别计一行，所以总量是「进队次数」而不是通话数。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SlaReportVO {

    @Schema(description = "统计开始日期 yyyy-MM-dd")
    private String begin;

    @Schema(description = "统计结束日期 yyyy-MM-dd，区间为闭区间")
    private String end;

    @Schema(description = "进队总量")
    private long total;

    @Schema(description = "接通量")
    private long answered;

    @Schema(description = "放弃量")
    private long abandoned;

    @Schema(description = "接听率，百分比，保留两位")
    private double answerRate;

    @Schema(description = "放弃率，百分比，保留两位")
    private double abandonRate;

    @Schema(description = "接通平均等待秒数，从进队到离开队列的时长")
    private long avgWaitSeconds;

    @Schema(description = "放弃平均等待秒数，来自 Asterisk abandon 事件的 holdtime")
    private long avgAbandonSeconds;

    @Schema(description = "服务水平：20 秒内接通的占比，百分比，保留两位")
    private double serviceLevel;

    @Schema(description = "半小时粒度趋势，固定 48 条（每 30 分钟一槽；跨天查询时同一槽位为多日合并值）")
    private List<SlaHourlyVO> slots;

    @Schema(description = "队列维度明细")
    private List<SlaQueueVO> queues;
}
