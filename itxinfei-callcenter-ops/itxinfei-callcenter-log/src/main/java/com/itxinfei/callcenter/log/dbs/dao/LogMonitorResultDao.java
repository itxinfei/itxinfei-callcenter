package com.itxinfei.callcenter.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.XfhjCrudService;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogMonitorResultMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorResult;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorResultDao extends XfhjCrudService<LogMonitorResultMapper, LogMonitorResult> {
}
