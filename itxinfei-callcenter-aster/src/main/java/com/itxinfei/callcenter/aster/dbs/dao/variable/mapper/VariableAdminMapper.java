package com.itxinfei.callcenter.aster.dbs.dao.variable.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.variable.VariableDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 智能体变量全字段更新 Mapper
 * <p>
 * 变量编辑要能清空 headers / forms / variable_info 三个 JSON 列，{@code updateById} 会忽略 null；
 * 统一序列化后 CAST 写入，避免 UpdateWrapper 丢失类型处理器。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface VariableAdminMapper extends CallcenterBaseMapper<VariableDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Update("""
            UPDATE call_variable SET
                name = #{variable.name},
                url = #{variable.url},
                method = #{variable.method},
                headers = CAST(#{headers,jdbcType=VARCHAR} AS JSON),
                forms = CAST(#{forms,jdbcType=VARCHAR} AS JSON),
                variable_info = CAST(#{variableInfo,jdbcType=VARCHAR} AS JSON),
                status = #{variable.status}
            WHERE id = #{variable.id} AND delete_time = 0
            """)
    int updateAllFields(@Param("variable") VariableDO variable,
                        @Param("headers") String headers,
                        @Param("forms") String forms,
                        @Param("variableInfo") String variableInfo);
}
