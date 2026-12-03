package com.itxinfei.xfhj.aster.dbs.dao.seat.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.seat.CallSeatDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

import static com.mybatisflex.core.query.QueryMethods.count;

/**
 * 人工坐席 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallSeatMapper extends JpowerBaseMapper<CallSeatDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 解除坐席与系统用户的绑定。
     *
     * <p>必须走显式 SQL：{@code updateById} 会忽略 null 字段，
     * 想"清空"user_id 用实体更新永远写不进去。</p>
     */
    @Update("UPDATE call_seat SET user_id = NULL WHERE id = #{id} AND tenant_code = #{tenantCode} AND delete_time = 0")
    int clearUserId(@Param("id") Long id, @Param("tenantCode") String tenantCode);
}
