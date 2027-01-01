package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 录音质检分页条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "录音质检查询条件")
public class QualityInspectQueryVO {

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "等级 1:优秀 2:合格 3:待改进")
    private Integer level;

    @Schema(description = "质检人，模糊匹配")
    private String inspector;
}
