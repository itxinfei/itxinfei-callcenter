package com.itxinfei.callcenter.aster.dbs.dao.schedule.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 日程 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallScheduleMapper extends XfhjBaseMapper<CallScheduleDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
