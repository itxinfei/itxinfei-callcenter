package com.itxinfei.callcenter.aster.dbs.dao.billing;

import com.itxinfei.callcenter.aster.dbs.dao.billing.mapper.CallLineRateMapper;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 线路费率 DAO
 *
 * @author itxinfei
 */
@Repository
public class CallLineRateDao extends CallcenterCrudService<CallLineRateMapper, CallLineRateDO> {
}
