package com.itxinfei.callcenter.aster.pojo.vo.skill;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.SkillHookPointEnum;
import com.itxinfei.callcenter.aster.constants.SkillTypeEnum;
import com.itxinfei.callcenter.aster.realtime.skill.dto.ActionDTO;
import com.itxinfei.callcenter.aster.realtime.skill.dto.RuleDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 智能体技能详情出参。
 *
 * <p>DEC-17：{@code GET /agent-skill/{id}} 原来直接返回 {@code AgentSkillDO}，基类内部字段一并外泄；
 * 本 VO 保留编辑回填要用的全量业务字段（含 conditionJson / actionJson）与 {@code createTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体技能详情")
public class AgentSkillVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "技能ID")
    private Long id;

    @Schema(description = "所属智能体ID（call_agent.id）")
    private Long agentId;

    @Schema(description = "技能名称")
    private String skillName;

    @Schema(description = "技能编码；工具型为模型路由键，同一智能体内须唯一且蛇形命名（如 query_order）")
    private String skillCode;

    @Schema(description = "技能描述；工具型技能关键的触发条件")
    private String description;

    @Schema(description = "技能类型")
    private SkillTypeEnum skillType;

    @Schema(description = "钩子挂载点；工具型为 NULL")
    private SkillHookPointEnum hookPoint;

    @Schema(description = "触发条件")
    private RuleDTO conditionJson;

    @Schema(description = "动作配置")
    private ActionDTO actionJson;

    @Schema(description = "链内执行顺序，越小越先执行；工具型恒为 0")
    private Integer orderNo;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
