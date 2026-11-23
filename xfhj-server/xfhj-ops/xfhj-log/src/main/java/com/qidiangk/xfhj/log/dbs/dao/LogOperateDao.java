package com.qidiangk.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogOperateMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogOperate;

/**
 * @author mr.g
 */
@Repository
public class LogOperateDao extends JpowerServiceImpl<LogOperateMapper, LogOperate> {
}
