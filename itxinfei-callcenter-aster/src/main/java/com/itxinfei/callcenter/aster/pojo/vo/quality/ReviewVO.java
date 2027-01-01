package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 质检复核参数：对抽检明细关联的质检记录改分并留下复核结论。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检复核参数")
public class ReviewVO {

    @Schema(description = "服务态度 0-20")
    private Integer scoreService;

    @Schema(description = "业务准确 0-20")
    private Integer scoreBusiness;

    @Schema(description = "沟通规范 0-20")
    private Integer scoreStandard;

    @Schema(description = "情绪控制 0-20")
    private Integer scoreEmotion;

    @Schema(description = "信息记录 0-20")
    private Integer scoreRecord;

    @Schema(description = "复核人")
    private String reviewer;

    @Schema(description = "复核意见")
    private String comment;
}
