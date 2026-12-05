package com.itxinfei.xfhj.aster.dbs.dao.number.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.number.CallNumberPoolCursorDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 号码池取号游标 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallNumberPoolCursorMapper extends XfhjBaseMapper<CallNumberPoolCursorDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
