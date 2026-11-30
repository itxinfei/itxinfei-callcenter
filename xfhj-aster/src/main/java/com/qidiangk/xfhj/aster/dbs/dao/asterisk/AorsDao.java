package com.qidiangk.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.asterisk.mapper.AorsMapper;
import com.qidiangk.xfhj.aster.dbs.entity.asterisk.AorsDO;

/**
 * @author mr.g
 */
@Repository
public class AorsDao extends JpowerServiceImpl<AorsMapper, AorsDO> {
}
