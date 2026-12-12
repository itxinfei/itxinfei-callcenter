package com.itxinfei.callcenter.aster.dbs.dao.ivr;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.XfhjCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.CallRouteMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;

/**
 * @author mr.g
 */
@Repository
public class CallRouteDao extends XfhjCrudService<CallRouteMapper, CallRouteDO> {
}
