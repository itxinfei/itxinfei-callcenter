package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentSkillDO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.AgentSkillListVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.AgentSkillVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillSimulateDTO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillSimulateVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 智能体技能 Service
 * <p>
 * 注意：呼叫中心的坐席技能组在 SkillGroupController（/skill）里，本类管智能体侧对话技能（call_agent_skill）。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IAgentSkillService extends BaseService<AgentSkillDO> {

    Pg<AgentSkillListVO> page(SkillQueryVO query);

    /** 详情含 conditionJson / actionJson（已按白名单出参），供编辑回填 */
    AgentSkillVO detail(Long id);

    boolean create(AgentSkillDO skill);

    /** 全字段覆盖；链路型改工具型时会把 conditionJson、hookPoint 清空 */
    boolean update(AgentSkillDO skill);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 技能试跑：用样例会话数据走一遍触发条件，不真正拨号、不执行动作
     *
     * @param id  技能ID
     * @param dto 样例数据
     * @return 命中结果与规则摘要
     */
    SkillSimulateVO simulate(Long id, SkillSimulateDTO dto);
}
