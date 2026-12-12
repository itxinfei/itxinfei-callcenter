package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.RegistrationsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.RegistrationsDO;

@Repository
public class RegistrationsDao extends CallcenterCrudService<RegistrationsMapper, RegistrationsDO> {
}
