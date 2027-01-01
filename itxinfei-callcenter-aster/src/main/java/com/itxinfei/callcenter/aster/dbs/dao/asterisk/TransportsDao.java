package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.TransportsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.TransportsDO;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class TransportsDao extends CallcenterCrudService<TransportsMapper, TransportsDO> {
}
