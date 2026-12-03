package com.itxinfei.xfhj.aster.dbs.dao.cdr;

import com.itxinfei.xfhj.aster.dbs.dao.cdr.mapper.CallInfoProfileMapper;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoProfileDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * 用户画像 Dao
 *
 * @author mr.g
 */
@Repository
public class CallInfoProfileDao extends JpowerServiceImpl<CallInfoProfileMapper, CallInfoProfileDO> {
}
