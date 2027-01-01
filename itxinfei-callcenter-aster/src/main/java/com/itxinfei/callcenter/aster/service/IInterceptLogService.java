package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.intercept.CallInterceptLogDO;
import com.itxinfei.callcenter.aster.pojo.vo.intercept.InterceptLogQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.intercept.InterceptLogVO;
import com.itxinfei.callcenter.aster.service.guard.GuardContext;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 外呼拦截记录服务（C1/C2/B3/N2 共用证据表）。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IInterceptLogService {

    /**
     * 写一条判定记录：拦截必写；放行默认不写（call_intercept_log.rule_type 非空，且放行量远大于拦截量）。
     * <p>号码入库前统一掩码。</p>
     */
    void record(GuardContext context, GuardDecision decision);

    /**
     * 拦截记录分页（当前租户），按创建时间倒序；用于管理端合规留痕查询（出参口径，DEC-17）。
     */
    Pg<InterceptLogVO> page(InterceptLogQueryVO query);
}
