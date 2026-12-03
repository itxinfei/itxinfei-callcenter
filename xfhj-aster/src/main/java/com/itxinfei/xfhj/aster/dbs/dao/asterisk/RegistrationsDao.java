package com.itxinfei.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.aster.dbs.dao.asterisk.mapper.RegistrationsMapper;
import com.itxinfei.xfhj.aster.dbs.entity.asterisk.RegistrationsDO;

@Repository
public class RegistrationsDao extends JpowerServiceImpl<RegistrationsMapper, RegistrationsDO> {
}
