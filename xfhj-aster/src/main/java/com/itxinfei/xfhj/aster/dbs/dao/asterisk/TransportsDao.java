package com.itxinfei.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.aster.dbs.dao.asterisk.mapper.TransportsMapper;
import com.itxinfei.xfhj.aster.dbs.entity.asterisk.TransportsDO;

/**
 * @author mr.g
 */
@Repository
public class TransportsDao extends JpowerServiceImpl<TransportsMapper, TransportsDO> {
}
