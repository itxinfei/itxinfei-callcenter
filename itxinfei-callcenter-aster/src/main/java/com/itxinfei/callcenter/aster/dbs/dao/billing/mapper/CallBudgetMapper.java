package com.itxinfei.callcenter.aster.dbs.dao.billing.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 月度预算 Mapper
 *
 * @author itxinfei
 */
@Mapper
public interface CallBudgetMapper extends CallcenterBaseMapper<CallBudgetDO> {
}
