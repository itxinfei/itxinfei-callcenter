package com.itxinfei.callcenter.aster.dbs.dao.agent.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentKnowledgeDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 知识库全字段更新 Mapper
 * <p>
 * 知识库编辑需要清空/切换 search_config、trigger_config 两个 JSON 列，{@code updateById} 会忽略 null；
 * 这里统一序列化后 CAST 写入，避免 UpdateWrapper 丢失类型处理器。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface KnowledgeAdminMapper extends CallcenterBaseMapper<AgentKnowledgeDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Update("""
            UPDATE call_agent_knowledge SET
                agent_id = #{kb.agentId},
                code = #{kb.code,jdbcType=VARCHAR},
                name = #{kb.name},
                description = #{kb.description,jdbcType=VARCHAR},
                trigger_type = #{kb.triggerType},
                source = #{kb.source},
                search_config = CAST(#{searchConfig,jdbcType=VARCHAR} AS JSON),
                trigger_config = CAST(#{triggerConfig,jdbcType=VARCHAR} AS JSON),
                similarity = #{kb.similarity},
                top_number = #{kb.topNumber},
                search_mode = #{kb.searchMode},
                enabled = #{kb.enabled}
            WHERE id = #{kb.id} AND delete_time = 0
            """)
    int updateAllFields(@Param("kb") AgentKnowledgeDO kb,
                        @Param("searchConfig") String searchConfig,
                        @Param("triggerConfig") String triggerConfig);
}
