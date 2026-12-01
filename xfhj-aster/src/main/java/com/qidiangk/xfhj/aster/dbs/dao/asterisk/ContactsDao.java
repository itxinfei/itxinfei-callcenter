package com.qidiangk.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.asterisk.mapper.ContactsMapper;
import com.qidiangk.xfhj.aster.dbs.entity.asterisk.ContactsDO;

@Repository
public class ContactsDao extends JpowerServiceImpl<ContactsMapper, ContactsDO> {
}