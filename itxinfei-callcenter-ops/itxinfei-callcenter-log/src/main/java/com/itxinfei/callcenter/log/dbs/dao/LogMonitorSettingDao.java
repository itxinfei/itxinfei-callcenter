package com.itxinfei.callcenter.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.XfhjCrudService;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogMonitorSettingMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorSetting;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorSettingDao extends XfhjCrudService<LogMonitorSettingMapper, LogMonitorSetting> {
}
