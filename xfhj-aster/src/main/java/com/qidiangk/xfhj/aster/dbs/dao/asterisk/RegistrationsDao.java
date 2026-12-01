package com.qidiangk.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.asterisk.mapper.RegistrationsMapper;
import com.qidiangk.xfhj.aster.dbs.entity.asterisk.RegistrationsDO;

@Repository
public class RegistrationsDao extends JpowerServiceImpl<RegistrationsMapper, RegistrationsDO> {
}
