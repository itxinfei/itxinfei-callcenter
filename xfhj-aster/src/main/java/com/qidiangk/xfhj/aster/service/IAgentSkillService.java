package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.xfhj.aster.pojo.vo.skill.AgentSkillListVO;
import com.qidiangk.xfhj.aster.pojo.vo.skill.SkillQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 智能体技能 Service
 * <p>
 * 注意：呼叫中心的坐席技能组在 SkillGroupController（/skill）里，本类管智能体侧对话技能（call_agent_skill）。
 *
 * @author 心飞
 */
public interface IAgentSkillService extends BaseService<AgentSkillDO> {

    Pg<AgentSkillListVO> page(SkillQueryVO query);

    /** 详情含 conditionJson / actionJson，供编辑回填 */
    AgentSkillDO detail(Long id);

    boolean create(AgentSkillDO skill);

    /** 全字段覆盖；链路型改工具型时会把 conditionJson、hookPoint 清空 */
    boolean update(AgentSkillDO skill);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
