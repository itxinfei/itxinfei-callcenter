package com.qidiangk.xfhj.aster.dbs.dao.ivr;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.ivr.mapper.CallRouteMapper;
import com.qidiangk.xfhj.aster.dbs.entity.ivr.CallRouteDO;

/**
 * @author mr.g
 */
@Repository
public class CallRouteDao extends JpowerServiceImpl<CallRouteMapper, CallRouteDO> {
}
