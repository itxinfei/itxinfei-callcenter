package com.itxinfei.callcenter.aster.dbs.dao.customer.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 客户档案 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallCustomerMapper extends CallcenterBaseMapper<CallCustomerDO> {
}
