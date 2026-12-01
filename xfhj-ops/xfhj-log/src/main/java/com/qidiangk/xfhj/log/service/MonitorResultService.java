package com.qidiangk.xfhj.log.service;

import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;
import com.qidiangk.xfhj.log.dbs.entity.LogMonitorResult;

import java.util.Map;

/**
 * @author mr.g
 */
public interface MonitorResultService extends BaseService<LogMonitorResult> {

    /**
     * 查询监控结果列表
     * @author mr.g
     * @param map 查询参数
     * @return 分页列表
     */
	Pg<LogMonitorResult> pageList(Map<String,Object> map);
}
