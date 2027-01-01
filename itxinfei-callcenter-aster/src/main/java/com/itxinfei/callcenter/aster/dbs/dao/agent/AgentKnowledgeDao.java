package com.itxinfei.callcenter.aster.dbs.dao.agent;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.AgentKnowledgeMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentKnowledgeListVO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeQueryVO;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.aster.dbs.entity.agent.table.AgentKnowledgeDOTableDef.AGENT_KNOWLEDGE_DO;

/**
 * 智能体知识库 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class AgentKnowledgeDao extends CallcenterCrudService<AgentKnowledgeMapper, AgentKnowledgeDO> implements BaseDaoWrapper<AgentKnowledgeDO> {

    /**
     * 查询启用的智能体知识库列表（会话装配时一次性加载，运行期不再查库）
     */
    public List<AgentKnowledgeDO> listByAgentId(String agentId) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(AgentKnowledgeDO::getAgentId, agentId)
                .eq(AgentKnowledgeDO::getEnabled, true));
    }

    /**
     * code 唯一性校验（应用层保证 agent 内唯一）
     *
     * @param agentId 智能体ID
     * @param code    知识库编码
     * @return 是否存在
     */
    public Boolean codeExist(Long agentId, String code) {
        return super.exists(Wrappers.getQueryWrapper()
                .eq(AgentKnowledgeDO::getAgentId, agentId)
                .eq(AgentKnowledgeDO::getCode, code));
    }

    /**
     * code 唯一性校验，编辑时排除自身
     *
     * @param agentId   智能体ID
     * @param code      知识库编码
     * @param excludeId 排除的知识库ID，新增时传 null
     * @return 是否已被其他记录占用
     */
    public Boolean codeExistSameAgent(Long agentId, String code, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper()
                .eq(AgentKnowledgeDO::getAgentId, agentId)
                .eq(AgentKnowledgeDO::getCode, code);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(AgentKnowledgeDO::getId, excludeId);
        }
        return super.exists(wrapper);
    }

    /**
     * 知识库分页列表（仅核心字段投影，排除 searchConfig/triggerConfig 两个 JSON 大字段；含创建人姓名填充）
     *
     * @param query 查询条件
     * @return 分页列表
     */
    public Pg<AgentKnowledgeListVO> page(KnowledgeQueryVO query) {
        Pg<AgentKnowledgeListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .select(AGENT_KNOWLEDGE_DO.ID.as(AgentKnowledgeListVO::getId),
                                AGENT_KNOWLEDGE_DO.AGENT_ID.as(AgentKnowledgeListVO::getAgentId),
                                AGENT_KNOWLEDGE_DO.CODE.as(AgentKnowledgeListVO::getCode),
                                AGENT_KNOWLEDGE_DO.NAME.as(AgentKnowledgeListVO::getName),
                                AGENT_KNOWLEDGE_DO.DESCRIPTION.as(AgentKnowledgeListVO::getDescription),
                                AGENT_KNOWLEDGE_DO.TRIGGER_TYPE.as(AgentKnowledgeListVO::getTriggerType),
                                AGENT_KNOWLEDGE_DO.SOURCE.as(AgentKnowledgeListVO::getSource),
                                AGENT_KNOWLEDGE_DO.SEARCH_MODE.as(AgentKnowledgeListVO::getSearchMode),
                                AGENT_KNOWLEDGE_DO.SIMILARITY.as(AgentKnowledgeListVO::getSimilarity),
                                AGENT_KNOWLEDGE_DO.TOP_NUMBER.as(AgentKnowledgeListVO::getTopNumber),
                                AGENT_KNOWLEDGE_DO.ENABLED.as(AgentKnowledgeListVO::getEnabled),
                                AGENT_KNOWLEDGE_DO.CREATE_TIME.as(AgentKnowledgeListVO::getCreateTime),
                                AGENT_KNOWLEDGE_DO.CREATE_USER.as(AgentKnowledgeListVO::getCreateUser))
                        .eq(AgentKnowledgeDO::getAgentId, query.getAgentId(), !Fc.isNull(query.getAgentId()))
                        .like(AgentKnowledgeDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(AgentKnowledgeDO::getSource, query.getSource(), !Fc.isNull(query.getSource()))
                        .eq(AgentKnowledgeDO::getTriggerType, query.getTriggerType(), !Fc.isNull(query.getTriggerType()))
                        .eq(AgentKnowledgeDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                        .orderBy(AGENT_KNOWLEDGE_DO.CREATE_TIME.desc()), AgentKnowledgeListVO.class);
        return pageConvert(pg, this::build);
    }

    /**
     * 知识库分页列表（仅核心字段投影，排除 searchConfig/triggerConfig 两个 JSON 大字段；含创建人姓名填充）
     *
     * @param map 查询条件
     * @return 分页列表
     */
    public Pg<AgentKnowledgeListVO> pageListVO(Map<String, Object> map) {
        Pg<AgentKnowledgeListVO> pg = getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper(map)
                        .select(AGENT_KNOWLEDGE_DO.ID.as(AgentKnowledgeListVO::getId),
                                AGENT_KNOWLEDGE_DO.AGENT_ID.as(AgentKnowledgeListVO::getAgentId),
                                AGENT_KNOWLEDGE_DO.CODE.as(AgentKnowledgeListVO::getCode),
                                AGENT_KNOWLEDGE_DO.NAME.as(AgentKnowledgeListVO::getName),
                                AGENT_KNOWLEDGE_DO.DESCRIPTION.as(AgentKnowledgeListVO::getDescription),
                                AGENT_KNOWLEDGE_DO.TRIGGER_TYPE.as(AgentKnowledgeListVO::getTriggerType),
                                AGENT_KNOWLEDGE_DO.SOURCE.as(AgentKnowledgeListVO::getSource),
                                AGENT_KNOWLEDGE_DO.SEARCH_MODE.as(AgentKnowledgeListVO::getSearchMode),
                                AGENT_KNOWLEDGE_DO.ENABLED.as(AgentKnowledgeListVO::getEnabled),
                                AGENT_KNOWLEDGE_DO.CREATE_TIME.as(AgentKnowledgeListVO::getCreateTime),
                                AGENT_KNOWLEDGE_DO.CREATE_USER.as(AgentKnowledgeListVO::getCreateUser))
                        .orderBy(AGENT_KNOWLEDGE_DO.CREATE_TIME.desc()), AgentKnowledgeListVO.class);
        return pageConvert(pg, this::build);
    }

    /**
     * 启用/停用知识库
     *
     * @param id      知识库ID
     * @param enabled 是否启用
     * @return 是否更新成功
     */
    public Boolean enable(Long id, Boolean enabled) {
        return super.update(UpdateWrapper.of(AgentKnowledgeDO.class)
                        .set(AgentKnowledgeDO::getEnabled, enabled).toEntity(),
                Wrappers.getQueryWrapper().eq(AgentKnowledgeDO::getId, id));
    }

    /**
     * 填充创建人姓名
     *
     * @param vo 知识库列表VO
     */
    private void build(AgentKnowledgeListVO vo) {
        if (Fc.notNull(vo) && Fc.notNull(vo.getCreateUser())) {
            CoreUserDTO user = UserCache.getById(vo.getCreateUser());
            if (Fc.notNull(user)) {
                vo.setCreateUserName(StrUtil.blankToDefault(user.getNickName(), user.getLoginId()));
            }
        }
    }
}
