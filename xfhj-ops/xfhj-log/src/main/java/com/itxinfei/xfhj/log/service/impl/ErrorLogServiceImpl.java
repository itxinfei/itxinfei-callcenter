package com.itxinfei.xfhj.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.xfhj.log.dbs.dao.mapper.LogErrorMapper;
import com.itxinfei.xfhj.log.dbs.entity.LogError;
import com.itxinfei.xfhj.log.service.ErrorLogService;

/**
 * @author mr.g
 */
@Service
@AllArgsConstructor
public class ErrorLogServiceImpl extends BaseServiceImpl<LogErrorMapper, LogError> implements ErrorLogService {

}
