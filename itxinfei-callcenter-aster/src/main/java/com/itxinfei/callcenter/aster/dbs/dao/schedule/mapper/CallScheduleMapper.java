package com.itxinfei.callcenter.aster.dbs.dao.schedule.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 日程 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallScheduleMapper extends CallcenterBaseMapper<CallScheduleDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
