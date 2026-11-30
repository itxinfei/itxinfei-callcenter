package com.qidiangk.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogMonitorParamMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogMonitorParam;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorParamDao extends JpowerServiceImpl<LogMonitorParamMapper, LogMonitorParam> {
}
