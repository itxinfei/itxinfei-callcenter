package com.itxinfei.callcenter.aster.dbs.dao.queue;

import com.itxinfei.callcenter.aster.dbs.dao.queue.mapper.SlaStatsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * SLA 报表查询。只读，数据由 {@code QueueEventRecorder} 从 AMI 队列事件写入。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class CallSlaDao {

    private final SlaStatsMapper slaStatsMapper;

    public Map<String, Object> overview(Date start, Date end, String queueName) {
        return slaStatsMapper.selectOverview(start, end, TenantContextHolder.getTenantCode(), queueName);
    }

    public List<Map<String, Object>> halfHourly(Date start, Date end, String queueName) {
        return slaStatsMapper.selectHalfHourly(start, end, TenantContextHolder.getTenantCode(), queueName);
    }

    public List<Map<String, Object>> queueRows(Date start, Date end, String queueName, int limit) {
        return slaStatsMapper.selectQueueRows(start, end, TenantContextHolder.getTenantCode(), queueName, limit);
    }
}
