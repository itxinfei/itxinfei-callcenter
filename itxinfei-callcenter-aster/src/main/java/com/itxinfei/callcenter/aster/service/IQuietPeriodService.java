package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;

import java.time.LocalTime;
import java.util.Optional;

/**
 * 租户禁呼时段服务（C1）
 *
 * @author itxinfei
 */
public interface IQuietPeriodService {

    /**
     * 当前是否落在租户的禁呼时段内。未配置或未启用任何时段时返回 false（不拦截）。
     *
     * @param tenantCode 租户编码
     * @param now        待判定的时刻（由调用方按业务时区传入，便于测试）
     */
    boolean isQuietNow(String tenantCode, LocalTime now);

    /**
     * 命中的禁呼时段；无命中返回空。
     */
    Optional<CallQuietPeriodDO> currentQuietPeriod(String tenantCode, LocalTime now);
}
