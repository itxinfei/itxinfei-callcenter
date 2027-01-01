package com.itxinfei.callcenter.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogMonitorParamMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorParam;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class LogMonitorParamDao extends CallcenterCrudService<LogMonitorParamMapper, LogMonitorParam> {
}
