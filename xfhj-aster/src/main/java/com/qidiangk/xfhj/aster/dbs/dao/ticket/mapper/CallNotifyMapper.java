package com.qidiangk.xfhj.aster.dbs.dao.ticket.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallNotifyDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 站内通知 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallNotifyMapper extends JpowerBaseMapper<CallNotifyDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
