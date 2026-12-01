package com.qidiangk.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.asterisk.mapper.AuthsMapper;
import com.qidiangk.xfhj.aster.dbs.entity.asterisk.AuthsDO;

/**
 *  Mapper
 *
 * @author 芋道源码
 */
@Repository
public class AuthsDao extends JpowerServiceImpl<AuthsMapper, AuthsDO> {
}
