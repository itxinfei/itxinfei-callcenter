package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.AuthsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AuthsDO;

/**
 *  Mapper
 *
 * @author 芋道源码
 */
@Repository
public class AuthsDao extends CallcenterCrudService<AuthsMapper, AuthsDO> {
}
