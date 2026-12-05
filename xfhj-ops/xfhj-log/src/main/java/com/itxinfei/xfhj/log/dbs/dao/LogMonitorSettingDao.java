package com.itxinfei.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.XfhjCrudService;
import com.itxinfei.xfhj.log.dbs.dao.mapper.LogMonitorSettingMapper;
import com.itxinfei.xfhj.log.dbs.entity.LogMonitorSetting;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorSettingDao extends XfhjCrudService<LogMonitorSettingMapper, LogMonitorSetting> {
}
