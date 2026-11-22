package com.qidiangk.smart.aster.dbs.dao.route.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.smart.aster.dbs.entity.route.CallRouteDO;
import org.apache.ibatis.annotations.Mapper;
import top.jpower.core.dbs.config.annotation.NoSqlLog;
import top.jpower.core.dbs.dbs.dao.mapper.base.JpowerBaseMapper;

/**
 * 路由 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallRouteMapper extends JpowerBaseMapper<CallRouteDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
