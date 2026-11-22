package com.qidiangk.smart.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通话概览统计
 *
 * @author 心飞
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

    @Schema(description = "平均通话时长（秒），已接听通话的接听至挂断时长")
    private long avgDurationSeconds;
}
