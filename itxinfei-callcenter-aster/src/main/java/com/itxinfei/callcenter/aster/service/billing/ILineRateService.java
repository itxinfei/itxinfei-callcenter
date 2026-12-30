package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;

import java.util.List;
import java.util.Optional;

/**
 * 线路费率读取（B1）。
 *
 * @author itxinfei
 */
public interface ILineRateService {

    /**
     * 取当前租户下指定维度的启用费率；没有则空（调用方按不计费处理，不得乱扣）。
     */
    Optional<CallLineRateDO> findEnabled(String dimensionCode, Long targetId);

    /**
     * 显式指定租户取费率：供调度/聚合等在 {@code TenantBroker.noneAs} 里使用，避免串租户。
     */
    Optional<CallLineRateDO> findEnabled(String tenantCode, String dimensionCode, Long targetId);

    /**
     * 列出当前租户指定维度的全部费率（管理页用；不分页，量级为线路/号码数）。
     */
    List<CallLineRateDO> list(String dimensionCode);
}
