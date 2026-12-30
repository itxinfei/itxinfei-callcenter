package com.itxinfei.callcenter.aster.service.billing.impl;

import com.itxinfei.callcenter.aster.dbs.dao.billing.CallLineRateDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.service.billing.ILineRateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Optional;

/**
 * 线路费率读取实现。
 *
 * <p>无匹配费率返回空，由调用方按「不计费」处理——宁可少扣不乱扣（docs/72 B1 口径）。</p>
 *
 * @author itxinfei
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LineRateServiceImpl implements ILineRateService {

    private final CallLineRateDao callLineRateDao;

    @Override
    public Optional<CallLineRateDO> findEnabled(String dimensionCode, Long targetId) {
        if (Fc.isBlank(dimensionCode) || Fc.isNull(targetId)) {
            return Optional.empty();
        }
        // 走默认租户过滤；查不到即空
        return Optional.ofNullable(callLineRateDao.getOne(Wrappers.getQueryWrapper()
                .eq(CallLineRateDO::getDimension, dimensionCode)
                .eq(CallLineRateDO::getTargetId, targetId)
                .eq(CallLineRateDO::getEnabled, Boolean.TRUE)));
    }

    @Override
    public Optional<CallLineRateDO> findEnabled(String tenantCode, String dimensionCode, Long targetId) {
        if (Fc.isBlank(tenantCode) || Fc.isBlank(dimensionCode) || Fc.isNull(targetId)) {
            return Optional.empty();
        }
        // 显式带租户条件：本方法预期在 TenantBroker.noneAs 里使用，SQL 层不再自动注入租户
        return Optional.ofNullable(callLineRateDao.getOne(Wrappers.getQueryWrapper()
                .eq(CallLineRateDO::getTenantCode, tenantCode)
                .eq(CallLineRateDO::getDimension, dimensionCode)
                .eq(CallLineRateDO::getTargetId, targetId)
                .eq(CallLineRateDO::getEnabled, Boolean.TRUE)));
    }

    @Override
    public List<CallLineRateDO> list(String dimensionCode) {
        if (Fc.isBlank(dimensionCode)) {
            return List.of();
        }
        return callLineRateDao.list(Wrappers.getQueryWrapper()
                .eq(CallLineRateDO::getDimension, dimensionCode)
                .orderBy(CallLineRateDO::getTargetId, true));
    }
}
