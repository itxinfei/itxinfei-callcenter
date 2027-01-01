package com.itxinfei.callcenter.aster.pojo.vo.skill;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 技能组查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SkillGroupQueryVO {

    @Schema(description = "技能组名称，模糊匹配")
    private String name;

    @Schema(description = "队列名，模糊匹配")
    private String queueName;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
