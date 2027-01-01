package com.itxinfei.callcenter.aster.dbs.dao.intercept.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.intercept.CallInterceptLogDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 外呼拦截记录 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallInterceptLogMapper extends CallcenterBaseMapper<CallInterceptLogDO> {
}
