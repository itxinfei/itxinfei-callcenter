package com.itxinfei.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.log.dbs.dao.mapper.LogErrorMapper;
import com.itxinfei.xfhj.log.dbs.entity.LogError;

/**
 * @author mr.g
 */
@Repository
public class LogErrorDao extends JpowerServiceImpl<LogErrorMapper, LogError> {
}
