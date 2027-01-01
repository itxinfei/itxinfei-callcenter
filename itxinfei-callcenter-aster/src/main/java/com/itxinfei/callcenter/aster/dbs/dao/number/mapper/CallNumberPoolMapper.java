package com.itxinfei.callcenter.aster.dbs.dao.number.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 号码池 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallNumberPoolMapper extends CallcenterBaseMapper<CallNumberPoolDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
