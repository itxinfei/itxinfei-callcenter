package com.qidiangk.xfhj.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.qidiangk.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogErrorMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogError;
import com.qidiangk.xfhj.log.service.ErrorLogService;

/**
 * @author mr.g
 */
@Service
@AllArgsConstructor
public class ErrorLogServiceImpl extends BaseServiceImpl<LogErrorMapper, LogError> implements ErrorLogService {

}
