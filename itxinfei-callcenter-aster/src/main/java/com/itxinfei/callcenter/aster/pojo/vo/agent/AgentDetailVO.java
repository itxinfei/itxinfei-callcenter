package com.itxinfei.callcenter.aster.pojo.vo.agent;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentSkillDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 智能体详情，附带技能与知识库配置
 *
 * @author itxinfei
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AgentDetailVO extends AgentDO {

    @Schema(description = "拦截/工具技能，按执行顺序升序")
    private List<AgentSkillDO> skills;

    @Schema(description = "知识库配置")
    private List<AgentKnowledgeDO> knowledges;
}
