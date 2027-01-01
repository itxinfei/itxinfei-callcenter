package com.itxinfei.callcenter.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogErrorMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogError;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class LogErrorDao extends CallcenterCrudService<LogErrorMapper, LogError> {
}
