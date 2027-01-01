package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.AorsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AorsDO;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class AorsDao extends CallcenterCrudService<AorsMapper, AorsDO> {
}
