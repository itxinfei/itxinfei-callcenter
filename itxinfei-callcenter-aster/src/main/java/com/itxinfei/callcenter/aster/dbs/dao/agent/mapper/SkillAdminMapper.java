package com.itxinfei.callcenter.aster.dbs.dao.agent.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentSkillDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 智能体技能全字段更新 Mapper
 * <p>
 * 技能编辑要能把 condition_json / action_json 清空或整体替换，{@code updateById} 会忽略 null；
 * 统一序列化后 CAST 写入 JSON 列，避免类型处理器在 UpdateWrapper 里失效。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface SkillAdminMapper extends CallcenterBaseMapper<AgentSkillDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Update("""
            UPDATE call_agent_skill SET
                agent_id = #{skill.agentId},
                skill_name = #{skill.skillName},
                skill_code = #{skill.skillCode,jdbcType=VARCHAR},
                description = #{skill.description,jdbcType=VARCHAR},
                skill_type = #{skill.skillType},
                hook_point = #{skill.hookPoint,jdbcType=VARCHAR},
                condition_json = CAST(#{conditionJson,jdbcType=VARCHAR} AS JSON),
                action_json = CAST(#{actionJson,jdbcType=VARCHAR} AS JSON),
                order_no = #{skill.orderNo},
                enabled = #{skill.enabled}
            WHERE id = #{skill.id} AND delete_time = 0
            """)
    int updateAllFields(@Param("skill") AgentSkillDO skill,
                        @Param("conditionJson") String conditionJson,
                        @Param("actionJson") String actionJson);
}
