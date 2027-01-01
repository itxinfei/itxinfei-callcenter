package com.itxinfei.callcenter.aster.pojo.vo.skill;

import com.itxinfei.callcenter.aster.constants.SkillTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 智能体技能分页条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体技能查询条件")
public class SkillQueryVO {

    @Schema(description = "所属智能体ID")
    private Long agentId;

    @Schema(description = "技能名称，模糊匹配")
    private String skillName;

    @Schema(description = "技能类型：INTERCEPTOR 链路型、FUNCTION 工具型")
    private SkillTypeEnum skillType;

    @Schema(description = "挂载点，仅链路型有意义；前端传枚举值（如 interceptUserText），服务层转枚举")
    private String hookPoint;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
