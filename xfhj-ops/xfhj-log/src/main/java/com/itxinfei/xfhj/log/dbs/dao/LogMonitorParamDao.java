package com.itxinfei.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.XfhjCrudService;
import com.itxinfei.xfhj.log.dbs.dao.mapper.LogMonitorParamMapper;
import com.itxinfei.xfhj.log.dbs.entity.LogMonitorParam;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorParamDao extends XfhjCrudService<LogMonitorParamMapper, LogMonitorParam> {
}
