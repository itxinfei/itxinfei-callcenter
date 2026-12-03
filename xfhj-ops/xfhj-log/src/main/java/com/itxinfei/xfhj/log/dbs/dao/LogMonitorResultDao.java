package com.itxinfei.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.log.dbs.dao.mapper.LogMonitorResultMapper;
import com.itxinfei.xfhj.log.dbs.entity.LogMonitorResult;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorResultDao extends JpowerServiceImpl<LogMonitorResultMapper, LogMonitorResult> {
}
