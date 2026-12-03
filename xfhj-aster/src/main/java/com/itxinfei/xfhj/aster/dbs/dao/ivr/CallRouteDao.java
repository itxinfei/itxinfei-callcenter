package com.itxinfei.xfhj.aster.dbs.dao.ivr;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.aster.dbs.dao.ivr.mapper.CallRouteMapper;
import com.itxinfei.xfhj.aster.dbs.entity.ivr.CallRouteDO;

/**
 * @author mr.g
 */
@Repository
public class CallRouteDao extends JpowerServiceImpl<CallRouteMapper, CallRouteDO> {
}
