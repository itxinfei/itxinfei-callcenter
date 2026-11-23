package com.qidiangk.smart.aster.dbs.dao.schedule.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.smart.aster.dbs.entity.schedule.CallScheduleDO;
import org.apache.ibatis.annotations.Mapper;
import top.jpower.core.dbs.config.annotation.NoSqlLog;
import top.jpower.core.dbs.dbs.dao.mapper.base.JpowerBaseMapper;

/**
 * 日程 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallScheduleMapper extends JpowerBaseMapper<CallScheduleDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
