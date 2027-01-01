package com.itxinfei.callcenter.aster.dbs.dao.quiet.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 租户禁呼时段 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallQuietPeriodMapper extends CallcenterBaseMapper<CallQuietPeriodDO> {
}
