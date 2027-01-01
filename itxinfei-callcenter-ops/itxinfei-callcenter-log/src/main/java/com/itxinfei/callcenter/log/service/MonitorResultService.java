package com.itxinfei.callcenter.log.service;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorResult;
import com.itxinfei.callcenter.log.pojo.vo.MonitorResultVO;

import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 */
public interface MonitorResultService extends BaseService<LogMonitorResult> {

    /**
     * 查询监控结果列表（DEC-17：出参用 VO，不裸返实体）
     * @author itxinfei（心飞为你飞）
     * @param map 查询参数
     * @return 分页的 VO 列表
     */
	Pg<MonitorResultVO> pageList(Map<String,Object> map);
}
