package com.itxinfei.callcenter.aster.pojo.vo.skill;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 坐席分配入参
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SeatSkillAssignVO {

    @Schema(description = "坐席ID")
    @NotNull(message = "坐席ID不能为空")
    private Long seatId;

    @Schema(description = "技能等级，数值越大越优先")
    private Integer level;
}
