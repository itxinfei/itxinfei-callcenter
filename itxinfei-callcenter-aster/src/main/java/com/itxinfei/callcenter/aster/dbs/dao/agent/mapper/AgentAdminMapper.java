package com.itxinfei.callcenter.aster.dbs.dao.agent.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 智能体全字段更新 Mapper
 * <p>
 * 智能体编辑需要清空描述、开场语、静默挂机等可选项，{@code updateById} 会忽略 null；
 * model_params 是 JSON 列，统一序列化后用 CAST 写入，避免 UpdateWrapper 丢失类型处理器。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface AgentAdminMapper extends CallcenterBaseMapper<AgentDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Update("""
            UPDATE call_agent SET
                name = #{agent.name},
                provider = #{agent.provider},
                model_id = #{agent.modelId},
                description = #{agent.description,jdbcType=VARCHAR},
                voice = #{agent.voice,jdbcType=VARCHAR},
                greeting = #{agent.greeting,jdbcType=VARCHAR},
                instructions = #{agent.instructions,jdbcType=LONGVARCHAR},
                turn_detection_threshold = #{agent.turnDetectionThreshold},
                silence_duration_ms = #{agent.silenceDurationMs},
                idle_timeout_ms = #{agent.idleTimeoutMs,jdbcType=INTEGER},
                idle_hangup_count = #{agent.idleHangupCount,jdbcType=INTEGER},
                idle_hangup_text = #{agent.idleHangupText,jdbcType=VARCHAR},
                model_params = CAST(#{modelParams,jdbcType=VARCHAR} AS JSON),
                status = #{agent.status}
            WHERE id = #{agent.id} AND delete_time = 0
            """)
    int updateAllFields(@Param("agent") AgentDO agent, @Param("modelParams") String modelParams);
}
