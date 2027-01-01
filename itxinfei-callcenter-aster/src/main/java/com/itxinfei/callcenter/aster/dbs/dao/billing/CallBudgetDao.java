package com.itxinfei.callcenter.aster.dbs.dao.billing;

import com.itxinfei.callcenter.aster.dbs.dao.billing.mapper.CallBudgetMapper;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 月度预算 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallBudgetDao extends CallcenterCrudService<CallBudgetMapper, CallBudgetDO> {
}
