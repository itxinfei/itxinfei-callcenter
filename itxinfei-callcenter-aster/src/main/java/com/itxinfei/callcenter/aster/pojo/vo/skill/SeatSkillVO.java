package com.itxinfei.callcenter.aster.pojo.vo.skill;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 技能组下的坐席
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SeatSkillVO {

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "工号")
    private String seatNo;

    @Schema(description = "姓名")
    private String name;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "技能等级")
    private Integer level;

    @Schema(description = "坐席状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理")
    private Integer status;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
