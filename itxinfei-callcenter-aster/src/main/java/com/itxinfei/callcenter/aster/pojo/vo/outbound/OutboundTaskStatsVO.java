package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 外呼任务号码量统计
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundTaskStatsVO {

    private Long taskId;

    private Long total;

    @Schema(description = "待拨打")
    private Long wait;

    @Schema(description = "已拨打")
    private Long played;

    @Schema(description = "拨打中")
    private Long playing;

    @Schema(description = "预测拨号全局开关是否开启（未开启时其余 pacing 字段仅供说明，不参与调度）")
    private Boolean pacingEnabled;

    @Schema(description = "任务级开关：null=跟随全局，true/false=按任务覆盖；实际是否生效由两者共同决定")
    private Boolean taskPacingEnabled;

    @Schema(description = "预测样本量：有挂断结果且能关联通话记录的最近外呼数")
    private Integer sampleSize;

    @Schema(description = "最近一段接通率 0~1；样本为空时为 null")
    private Double answerRate;

    @Schema(description = "最近一段平均通话时长（秒）")
    private Integer avgTalkSeconds;

    @Schema(description = "本轮建议并发：预测拨号生效时按 PacingPlanner 公式计算（范围 [minConcurrency, robotNum]），未生效时等于 robotNum")
    private Integer plannedConcurrency;

    @Schema(description = "任务配置的并发上限")
    private Integer robotNum;

    @Schema(description = "已拨打号码按结果码的分布；各 count 之和等于 played")
    private List<OutboundTaskResultCountVO> resultDist;
}
