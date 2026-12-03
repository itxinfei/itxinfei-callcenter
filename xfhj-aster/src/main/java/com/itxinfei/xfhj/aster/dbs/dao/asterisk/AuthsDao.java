package com.itxinfei.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.aster.dbs.dao.asterisk.mapper.AuthsMapper;
import com.itxinfei.xfhj.aster.dbs.entity.asterisk.AuthsDO;

/**
 *  Mapper
 *
 * @author 芋道源码
 */
@Repository
public class AuthsDao extends JpowerServiceImpl<AuthsMapper, AuthsDO> {
}
