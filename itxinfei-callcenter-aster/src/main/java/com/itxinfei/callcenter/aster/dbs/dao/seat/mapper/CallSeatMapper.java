package com.itxinfei.callcenter.aster.dbs.dao.seat.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

import static com.mybatisflex.core.query.QueryMethods.count;

/**
 * 人工坐席 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallSeatMapper extends CallcenterBaseMapper<CallSeatDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 解除坐席与系统用户的绑定。
     *
     * <p>必须走显式 SQL：{@code updateById} 会忽略 null 字段，
     * 想"清空"user_id 用实体更新永远写不进去。</p>
     */
    @Update("UPDATE call_seat SET user_id = NULL WHERE id = #{id} AND tenant_code = #{tenantCode} AND delete_time = 0")
    int clearUserId(@Param("id") Long id, @Param("tenantCode") String tenantCode);

    /**
     * 绑定坐席与系统用户。与解绑对称的独立入口，换绑不需要整实体更新。
     */
    @Update("UPDATE call_seat SET user_id = #{userId} WHERE id = #{id} AND tenant_code = #{tenantCode} AND delete_time = 0")
    int bindUserId(@Param("id") Long id, @Param("userId") Long userId, @Param("tenantCode") String tenantCode);
}
