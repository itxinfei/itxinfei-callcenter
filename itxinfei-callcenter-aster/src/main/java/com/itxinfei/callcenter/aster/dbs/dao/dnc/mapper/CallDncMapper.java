package com.itxinfei.callcenter.aster.dbs.dao.dnc.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 禁呼名单 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallDncMapper extends CallcenterBaseMapper<CallDncDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
