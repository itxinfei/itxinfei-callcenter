package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通话报表的单个维度行（坐席或线路）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CdrDimensionStatVO {

    @Schema(description = "维度值：坐席为分机号，线路为中继线路名")
    private String key;

    @Schema(description = "通话总数")
    private Long total = 0L;

    @Schema(description = "接通数")
    private Long answered = 0L;

    @Schema(description = "未接数")
    private Long missed = 0L;

    @Schema(description = "呼入数")
    private Long inbound = 0L;

    @Schema(description = "呼出数")
    private Long outbound = 0L;

    @Schema(description = "转人工数")
    private Long transferred = 0L;

    @Schema(description = "接通率，百分比，保留两位")
    private Double answerRate;

    @Schema(description = "通话总时长（秒）")
    private Long talkSeconds = 0L;

    @Schema(description = "平均通话时长（秒）")
    private Long avgSeconds = 0L;

    @Schema(description = "通话时长占比，该维度通话总秒数 / 本次全部维度合计，保留两位；未分配行也参与分母")
    private Double talkShare;
}
