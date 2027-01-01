package com.itxinfei.callcenter.log.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.dao.LogMonitorResultDao;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogMonitorResultMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorResult;
import com.itxinfei.callcenter.log.pojo.vo.MonitorResultVO;
import com.itxinfei.callcenter.log.service.MonitorResultService;

import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class MonitorResultServiceImpl extends BaseServiceImpl<LogMonitorResultMapper, LogMonitorResult> implements MonitorResultService {

    private final LogMonitorResultDao monitorResultDao;

    @Override
    public Pg<MonitorResultVO> pageList(Map<String, Object> map) {
        Pg<LogMonitorResult> pg = monitorResultDao.pg(Wrappers.getQueryWrapper(map).orderBy(LogMonitorResult::getCreateTime).desc());
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    /** DEC-17：实体转 VO，只搬运出参白名单字段（同名字段一次拷贝，时间格式由 VO 注解决定） */
    private MonitorResultVO toVO(LogMonitorResult row) {
        MonitorResultVO vo = new MonitorResultVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }
}
