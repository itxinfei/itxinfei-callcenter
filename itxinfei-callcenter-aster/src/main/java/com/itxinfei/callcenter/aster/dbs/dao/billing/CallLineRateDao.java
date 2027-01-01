package com.itxinfei.callcenter.aster.dbs.dao.billing;

import com.itxinfei.callcenter.aster.dbs.dao.billing.mapper.CallLineRateMapper;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.List;

/**
 * 线路费率 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallLineRateDao extends CallcenterCrudService<CallLineRateMapper, CallLineRateDO> {

    /**
     * 列出指定维度下所有启用费率（聚合/预算场景用；调用方需自行处理租户口径）。
     */
    public List<CallLineRateDO> listEnabledByDimension(String dimensionCode) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallLineRateDO::getDimension, dimensionCode)
                .eq(CallLineRateDO::getEnabled, Boolean.TRUE));
    }
}
