package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.qidiangk.xfhj.aster.pojo.vo.agent.AgentKnowledgeListVO;
import com.qidiangk.xfhj.aster.pojo.vo.knowledge.KnowledgeQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 智能体知识库 Service
 * <p>
 * 注意：maxkb 模块已有 IKnowledgeService（MaxKB 知识库下拉），本类专管智能体侧的 KB-RAG 配置，勿合并。
 *
 * @author 心飞
 */
public interface IAgentKnowledgeService extends BaseService<AgentKnowledgeDO> {

    Pg<AgentKnowledgeListVO> page(KnowledgeQueryVO query);

    /** 详情含 searchConfig / triggerConfig，供编辑回填 */
    AgentKnowledgeDO detail(Long id);

    boolean create(AgentKnowledgeDO knowledge);

    /** 全字段覆盖，允许把 triggerConfig 清空（拦截器改工具调用时） */
    boolean update(AgentKnowledgeDO knowledge);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
