package com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskLineDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 外呼任务-线路池 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface OutTaskLineMapper extends CallcenterBaseMapper<OutTaskLineDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
