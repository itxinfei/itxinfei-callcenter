package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaReportVO;

/**
 * SLA 报表服务：服务水平、放弃率、平均等待与时段趋势。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallSlaService {

    /**
     * 按天或区间统计。begin、end 都支持 yyyy-MM-dd；都不传时取今天，只传其一时另一个取同一天。
     *
     * @param begin    开始日期，可空
     * @param end      结束日期，可空
     * @param queueName 队列名过滤，可空表示全部队列
     * @param limit    队列维度最多返回行数
     */
    SlaReportVO report(String begin, String end, String queueName, int limit);
}
