package com.itxinfei.callcenter.aster.pojo.vo.skill;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.SkillActionTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillHookPointEnum;
import com.itxinfei.callcenter.aster.constants.SkillTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 智能体技能列表 VO
 * <p>
 * 不含 condition_json / action_json 两个配置大字段，动作类型单列出来供列表展示；
 * 编辑回填走详情接口，拿完整配置。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体技能列表 VO")
public class AgentSkillListVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "技能ID")
    private Long id;

    @Schema(description = "所属智能体ID")
    private Long agentId;

    @Schema(description = "技能名称")
    private String skillName;

    @Schema(description = "技能编码")
    private String skillCode;

    @Schema(description = "技能描述")
    private String description;

    @Schema(description = "技能类型")
    private SkillTypeEnum skillType;

    @Schema(description = "挂载点")
    private SkillHookPointEnum hookPoint;

    @Schema(description = "执行动作类型")
    private SkillActionTypeEnum actionType;

    @Schema(description = "链内顺序")
    private Integer orderNo;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime createTime;

    @Schema(description = "创建人姓名")
    private String createUserName;
}
