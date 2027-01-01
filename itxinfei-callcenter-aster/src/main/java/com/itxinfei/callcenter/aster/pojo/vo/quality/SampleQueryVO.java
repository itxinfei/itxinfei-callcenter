package com.itxinfei.callcenter.aster.pojo.vo.quality;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 质检抽检任务查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检抽检任务查询条件")
public class SampleQueryVO {

    @Schema(description = "任务名称（模糊）")
    private String name;

    @Schema(description = "状态 0待执行 1已执行")
    private Integer status;
}
