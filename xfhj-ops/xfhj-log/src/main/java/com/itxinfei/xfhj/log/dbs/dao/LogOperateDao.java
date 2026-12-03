package com.itxinfei.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.log.dbs.dao.mapper.LogOperateMapper;
import com.itxinfei.xfhj.log.dbs.entity.LogOperate;

/**
 * @author mr.g
 */
@Repository
public class LogOperateDao extends JpowerServiceImpl<LogOperateMapper, LogOperate> {
}
