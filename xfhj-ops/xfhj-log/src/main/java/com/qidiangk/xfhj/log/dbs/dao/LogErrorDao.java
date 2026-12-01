package com.qidiangk.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogErrorMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogError;

/**
 * @author mr.g
 */
@Repository
public class LogErrorDao extends JpowerServiceImpl<LogErrorMapper, LogError> {
}
