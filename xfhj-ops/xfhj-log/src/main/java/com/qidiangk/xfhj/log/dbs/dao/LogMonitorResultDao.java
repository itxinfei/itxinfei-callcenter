package com.qidiangk.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogMonitorResultMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogMonitorResult;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorResultDao extends JpowerServiceImpl<LogMonitorResultMapper, LogMonitorResult> {
}
