package com.itxinfei.callcenter.aster.dbs.dao.route.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 路由 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface RouteMapper extends CallcenterBaseMapper<CallRouteDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 清空路由的日程引用。updateById 会忽略 null 字段，这里单独落一条更新，
     * 否则前端把「不限时间」改回空值后，旧日程仍会继续拦截呼叫。
     */
    @NoSqlLog
    @Update("UPDATE call_route SET schedule_id = NULL WHERE id = #{id}")
    int clearSchedule(@Param("id") Long id);
}
