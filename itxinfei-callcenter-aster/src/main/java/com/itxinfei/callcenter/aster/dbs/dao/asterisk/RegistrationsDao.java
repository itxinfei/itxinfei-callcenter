package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.XfhjCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.RegistrationsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.RegistrationsDO;

@Repository
public class RegistrationsDao extends XfhjCrudService<RegistrationsMapper, RegistrationsDO> {
}
