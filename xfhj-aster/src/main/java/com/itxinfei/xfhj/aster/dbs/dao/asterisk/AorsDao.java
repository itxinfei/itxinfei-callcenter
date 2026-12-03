package com.itxinfei.xfhj.aster.dbs.dao.asterisk;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.aster.dbs.dao.asterisk.mapper.AorsMapper;
import com.itxinfei.xfhj.aster.dbs.entity.asterisk.AorsDO;

/**
 * @author mr.g
 */
@Repository
public class AorsDao extends JpowerServiceImpl<AorsMapper, AorsDO> {
}
