package com.itxinfei.xfhj.aster.dbs.dao.agent.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.agent.AgentProfileDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 用户画像模版全字段更新 Mapper
 * <p>
 * 画像的 template / name 允许为空，{@code updateById} 会忽略 null，导致清空失败；
 * 这里显式 set，保证空值能写进库。
 *
 * @author 心飞
 */
@Mapper
public interface ProfileAdminMapper extends JpowerBaseMapper<AgentProfileDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Update("""
            UPDATE call_agent_profile SET
                title = #{profile.title},
                template = #{profile.template,jdbcType=LONGVARCHAR},
                name = #{profile.name,jdbcType=VARCHAR},
                enabled = #{profile.enabled}
            WHERE id = #{profile.id} AND delete_time = 0
            """)
    int updateAllFields(@org.apache.ibatis.annotations.Param("profile") AgentProfileDO profile);
}
