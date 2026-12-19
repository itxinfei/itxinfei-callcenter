package com.itxinfei.callcenter.aster.dbs.dao.ivr;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.CallRouteMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;

/**
 * @author itxinfei
 */
@Repository
public class CallRouteDao extends CallcenterCrudService<CallRouteMapper, CallRouteDO> {
}
