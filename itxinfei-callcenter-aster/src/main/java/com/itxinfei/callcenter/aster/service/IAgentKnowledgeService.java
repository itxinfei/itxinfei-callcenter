package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentKnowledgeListVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentKnowledgeVO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeTestDTO;
import com.itxinfei.callcenter.aster.pojo.vo.knowledge.KnowledgeTestVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 智能体知识库 Service
 * <p>
 * 注意：maxkb 模块已有 IKnowledgeService（MaxKB 知识库下拉），本类专管智能体侧的 KB-RAG 配置，勿合并。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IAgentKnowledgeService extends BaseService<AgentKnowledgeDO> {

    Pg<AgentKnowledgeListVO> page(KnowledgeQueryVO query);

    /** 详情含 searchConfig / triggerConfig（已按白名单出参），供编辑回填 */
    AgentKnowledgeVO detail(Long id);

    boolean create(AgentKnowledgeDO knowledge);

    /** 全字段覆盖，允许把 triggerConfig 清空（拦截器改工具调用时） */
    boolean update(AgentKnowledgeDO knowledge);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 检索试搜：用当前知识库配置现场调用一次检索，验证连通性与命中效果
     *
     * @param id  知识库ID
     * @param dto 检索问题与片段数
     * @return 命中片段与耗时；检索失败在 error 字段返回原因
     */
    KnowledgeTestVO testRetrieve(Long id, KnowledgeTestDTO dto);
}
