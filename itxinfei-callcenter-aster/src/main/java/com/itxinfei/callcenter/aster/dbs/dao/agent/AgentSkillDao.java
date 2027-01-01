package com.itxinfei.callcenter.aster.dbs.dao.agent;

import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.constants.SkillActionTypeEnum;
import com.itxinfei.callcenter.aster.constants.SkillHookPointEnum;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.AgentSkillMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentSkillDO;
import com.itxinfei.callcenter.aster.pojo.vo.skill.SkillQueryVO;
import com.itxinfei.callcenter.aster.realtime.skill.dto.ActionDTO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

import static com.itxinfei.callcenter.aster.dbs.entity.agent.table.AgentSkillDOTableDef.AGENT_SKILL_DO;

/**
 * 智能体对话机器人 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class AgentSkillDao extends CallcenterCrudService<AgentSkillMapper, AgentSkillDO> implements BaseDaoWrapper<AgentSkillDO> {

    /**
     * 查询启用的智能体技能列表
     */
    public List<AgentSkillDO> listByAgentId(String agentId) {
        return super.list(Wrappers.getQueryWrapper().eq(AgentSkillDO::getAgentId, agentId).eq(AgentSkillDO::getEnabled, true));
    }

    /**
     * 启用停用
     */
    public Boolean enable(Long id, Boolean enable) {
        return super.update(UpdateWrapper.of(AgentSkillDO.class).set(AgentSkillDO::getEnabled, enable).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentSkillDO::getId, id));
    }

    /**
     * CODE是否存在
     *
     * @param agentId
     * @param code
     * @return
     */
    public Boolean codeExist(Long agentId, String code) {
        return super.exists(Wrappers.getQueryWrapper().eq(AgentSkillDO::getAgentId, agentId).eq(AgentSkillDO::getSkillCode, code));
    }

    /**
     * CODE 唯一性校验，编辑时排除自身
     *
     * @param agentId   智能体ID
     * @param code      技能编码
     * @param excludeId 排除的技能ID，新增传 null
     * @return 是否已被同智能体其他技能占用
     */
    public Boolean codeExistSameAgent(Long agentId, String code, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper()
                .eq(AgentSkillDO::getAgentId, agentId)
                .eq(AgentSkillDO::getSkillCode, code);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(AgentSkillDO::getId, excludeId);
        }
        return super.exists(wrapper);
    }

    /**
     * 技能分页（返回实体，服务层再裁剪成 VO 并补动作类型，避免 JSON 列投影到 VO 失败）
     *
     * @param query     查询条件
     * @param hookPoint 挂载点，服务层已转成枚举（查询参数不能直接绑定 @JsonValue 枚举）
     * @return 分页实体列表
     */
    public Pg<AgentSkillDO> page(SkillQueryVO query, SkillHookPointEnum hookPoint) {
        return getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .eq(AgentSkillDO::getAgentId, query.getAgentId(), !Fc.isNull(query.getAgentId()))
                        .like(AgentSkillDO::getSkillName, query.getSkillName(), Fc.isNotBlank(query.getSkillName()))
                        .eq(AgentSkillDO::getSkillType, query.getSkillType(), !Fc.isNull(query.getSkillType()))
                        .eq(AgentSkillDO::getHookPoint, hookPoint, !Fc.isNull(hookPoint))
                        .eq(AgentSkillDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                        .orderBy(AGENT_SKILL_DO.ORDER_NO.asc(), AGENT_SKILL_DO.CREATE_TIME.asc()), AgentSkillDO.class);
    }

    /**
     * 执行动作列表
     */
    public List<ActionDTO> variables(Long agentId, Long skillId) {
        return super.list(Wrappers.getQueryWrapper()
                .select(AgentSkillDO::getActionJson)
                .eq(AgentSkillDO::getAgentId, agentId)
                .and(AGENT_SKILL_DO.ACTION_JSON.like(SkillActionTypeEnum.HTTP.getValue()).or(AGENT_SKILL_DO.ACTION_JSON.like(SkillActionTypeEnum.VARIABLE.getValue())))
                .ne(AgentSkillDO::getId, skillId, Fc.notNull(skillId)))
                .stream()
                .map(AgentSkillDO::getActionJson)
                .filter(Fc::notNull)
                .toList();
    }
}
