package com.itxinfei.callcenter.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.XfhjCrudService;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogMonitorParamMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorParam;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorParamDao extends XfhjCrudService<LogMonitorParamMapper, LogMonitorParam> {
}
