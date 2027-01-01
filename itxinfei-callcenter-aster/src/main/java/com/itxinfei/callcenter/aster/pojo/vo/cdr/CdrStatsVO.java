package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 通话概览统计
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CdrStatsVO {

    @Schema(description = "统计日期 yyyy-MM-dd")
    private String date;

    @Schema(description = "通话总数")
    private long totalCalls;

    @Schema(description = "已接听数")
    private long answeredCalls;

    @Schema(description = "呼入数")
    private long inboundCalls;

    @Schema(description = "呼出数")
    private long outboundCalls;

    @Schema(description = "内部通话数")
    private long innerCalls;

    @Schema(description = "AI 独立完成数（呼入、未转人工且已接听）")
    private long aiCalls;

    @Schema(description = "转人工数")
    private long transferCalls;

    @Schema(description = "接通率，百分比，保留两位")
    private double answerRate;

    @Schema(description = "AI 完成率，按已接听通话计算，保留两位")
    private double aiRate;

    @Schema(description = "转人工占比，转人工数 / 已接听数，保留两位；与 AI 完成率同分母")
    private double transferRate;

    @Schema(description = "平均通话时长（秒），已接听通话的接听至挂断时长")
    private long avgDurationSeconds;

    @Schema(description = "今日 24 小时通话分布，固定 24 条，凌晨到深夜顺序")
    private List<CdrHourlyStatVO> hourly;

    @Schema(description = "今日 48 个半小时通话分布，固定 48 条，00:00-00:30 起顺序")
    private List<CdrHalfHourStatVO> halfHourly;
}
