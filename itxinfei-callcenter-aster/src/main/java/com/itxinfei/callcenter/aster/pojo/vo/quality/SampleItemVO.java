package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 质检抽检明细行：复核状态 + 通话与分数信息
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检抽检明细行")
public class SampleItemVO {

    @Schema(description = "明细ID")
    private Long id;

    @Schema(description = "抽检任务ID")
    private Long sampleId;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "质检记录ID（未质检通过时为空）")
    private Long inspectId;

    @Schema(description = "复核状态 0待复核 1已复核")
    private Integer status;

    @Schema(description = "复核人")
    private String reviewer;

    @Schema(description = "复核时间")
    private Date reviewTime;

    @Schema(description = "复核意见")
    private String reviewComment;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "拨打时间")
    private Date callTime;

    @Schema(description = "质检总分")
    private Integer totalScore;

    @Schema(description = "等级 1优秀 2合格 3待改进")
    private Integer level;
}
