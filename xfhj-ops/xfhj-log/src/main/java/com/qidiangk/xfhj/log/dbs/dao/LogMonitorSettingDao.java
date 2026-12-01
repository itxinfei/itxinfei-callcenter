package com.qidiangk.xfhj.log.dbs.dao;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogMonitorSettingMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogMonitorSetting;

/**
 * @author mr.g
 */
@Repository
public class LogMonitorSettingDao extends JpowerServiceImpl<LogMonitorSettingMapper, LogMonitorSetting> {
}
