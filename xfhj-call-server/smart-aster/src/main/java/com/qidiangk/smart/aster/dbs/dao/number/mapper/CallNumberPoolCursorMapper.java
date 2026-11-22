package com.qidiangk.smart.aster.dbs.dao.number.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.smart.aster.dbs.entity.number.CallNumberPoolCursorDO;
import org.apache.ibatis.annotations.Mapper;
import top.jpower.core.dbs.config.annotation.NoSqlLog;
import top.jpower.core.dbs.dbs.dao.mapper.base.JpowerBaseMapper;

/**
 * 号码池取号游标 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallNumberPoolCursorMapper extends JpowerBaseMapper<CallNumberPoolCursorDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
