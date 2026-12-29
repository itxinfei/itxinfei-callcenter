package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.service.guard.GuardContext;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;

/**
 * 外呼拦截记录服务（C1/C2/B3/N2 共用证据表）。
 *
 * @author itxinfei
 */
public interface IInterceptLogService {

    /**
     * 写一条判定记录：拦截必写；放行默认不写（call_intercept_log.rule_type 非空，且放行量远大于拦截量）。
     * <p>号码入库前统一掩码。</p>
     */
    void record(GuardContext context, GuardDecision decision);
}
