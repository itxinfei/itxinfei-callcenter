package com.qidiangk.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.asterisk.mapper.TransportsMapper;
import com.qidiangk.xfhj.aster.dbs.entity.asterisk.TransportsDO;

/**
 * @author mr.g
 */
@Repository
public class TransportsDao extends JpowerServiceImpl<TransportsMapper, TransportsDO> {
}
