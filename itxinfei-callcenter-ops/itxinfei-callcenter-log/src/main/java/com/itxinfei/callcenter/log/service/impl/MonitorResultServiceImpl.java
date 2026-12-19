package com.itxinfei.callcenter.log.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.dao.LogMonitorResultDao;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogMonitorResultMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorResult;
import com.itxinfei.callcenter.log.service.MonitorResultService;

import java.util.Map;

/**
 * @author itxinfei
 */
@Service
@RequiredArgsConstructor
public class MonitorResultServiceImpl extends BaseServiceImpl<LogMonitorResultMapper, LogMonitorResult> implements MonitorResultService {

    private final LogMonitorResultDao monitorResultDao;

    @Override
    public Pg<LogMonitorResult> pageList(Map<String, Object> map) {
        return monitorResultDao.pg(Wrappers.getQueryWrapper(map).orderBy(LogMonitorResult::getCreateTime).desc());
    }
}
