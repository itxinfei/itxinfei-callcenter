package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.ContactsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.ContactsDO;

@Repository
public class ContactsDao extends CallcenterCrudService<ContactsMapper, ContactsDO> {
}