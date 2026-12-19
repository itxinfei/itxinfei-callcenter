package com.itxinfei.callcenter.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogErrorMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogError;
import com.itxinfei.callcenter.log.service.ErrorLogService;

/**
 * @author itxinfei
 */
@Service
@AllArgsConstructor
public class ErrorLogServiceImpl extends BaseServiceImpl<LogErrorMapper, LogError> implements ErrorLogService {

}
