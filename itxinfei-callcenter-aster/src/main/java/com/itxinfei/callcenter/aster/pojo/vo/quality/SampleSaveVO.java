package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Date;

/**
 * 质检抽检任务创建参数
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检抽检任务创建参数")
public class SampleSaveVO {

    @Schema(description = "任务名称")
    @NotEmpty(message = "任务名称不能为空")
    private String name;

    @Schema(description = "抽检比例 1-100（百分比）")
    @NotNull(message = "抽检比例不能为空")
    private Integer ratio;

    @Schema(description = "抽检通话起始时间")
    @NotNull(message = "起始时间不能为空")
    private Date beginTime;

    @Schema(description = "抽检通话结束时间")
    @NotNull(message = "结束时间不能为空")
    private Date endTime;

    @Schema(description = "备注")
    private String remark;
}
