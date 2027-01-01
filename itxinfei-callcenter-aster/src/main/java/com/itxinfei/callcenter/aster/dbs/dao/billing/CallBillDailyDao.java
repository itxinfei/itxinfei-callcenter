package com.itxinfei.callcenter.aster.dbs.dao.billing;

import com.itxinfei.callcenter.aster.dbs.dao.billing.mapper.CallBillDailyMapper;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 日终账单 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallBillDailyDao extends CallcenterCrudService<CallBillDailyMapper, CallBillDailyDO> {
}
