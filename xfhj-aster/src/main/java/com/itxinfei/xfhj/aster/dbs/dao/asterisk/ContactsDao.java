package com.itxinfei.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.aster.dbs.dao.asterisk.mapper.ContactsMapper;
import com.itxinfei.xfhj.aster.dbs.entity.asterisk.ContactsDO;

@Repository
public class ContactsDao extends JpowerServiceImpl<ContactsMapper, ContactsDO> {
}