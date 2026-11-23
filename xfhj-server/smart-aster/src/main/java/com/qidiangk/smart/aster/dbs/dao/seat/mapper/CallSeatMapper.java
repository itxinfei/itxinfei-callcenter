package com.qidiangk.smart.aster.dbs.dao.seat.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import org.apache.ibatis.annotations.Mapper;
import top.jpower.core.dbs.config.annotation.NoSqlLog;
import top.jpower.core.dbs.dbs.dao.mapper.base.JpowerBaseMapper;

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
}
