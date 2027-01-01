package com.itxinfei.callcenter.aster.pojo.vo.sla;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * SLA 队列维度明细行。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SlaQueueVO {

    @Schema(description = "Asterisk 物理队列名")
    private String queueName;

    @Schema(description = "进队量")
    private long total;

    @Schema(description = "接通量")
    private long answered;

    @Schema(description = "放弃量")
    private long abandoned;

    @Schema(description = "接听率，百分比，保留两位")
    private double answerRate;

    @Schema(description = "放弃率，百分比，保留两位")
    private double abandonRate;

    @Schema(description = "接通平均等待秒数")
    private long avgWaitSeconds;

    @Schema(description = "服务水平：20 秒内接通的占比，百分比，保留两位")
    private double serviceLevel;
}
