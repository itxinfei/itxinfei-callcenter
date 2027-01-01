package com.itxinfei.callcenter.aster.pojo.vo.skill;

import com.itxinfei.callcenter.aster.constants.SkillActionTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillHookPointEnum;
import com.itxinfei.callcenter.aster.constants.SkillTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 技能试跑结果
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "技能试跑结果")
public class SkillSimulateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "技能ID")
    private Long id;

    @Schema(description = "技能名称")
    private String skillName;

    @Schema(description = "技能类型")
    private SkillTypeEnum skillType;

    @Schema(description = "挂载点")
    private SkillHookPointEnum hookPoint;

    @Schema(description = "执行动作")
    private SkillActionTypeEnum actionType;

    @Schema(description = "技能当前是否启用；停用技能真实通话不会装配")
    private Boolean enabled;

    @Schema(description = "条件是否命中")
    private Boolean matched;

    @Schema(description = "条件规则的可读摘要，便于核对样例数据是否打到了预期规则")
    private List<String> ruleSummary;

    @Schema(description = "试跑说明：工具型、含模型理解规则等情况会在此提示")
    private String note;
}
