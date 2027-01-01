package com.itxinfei.callcenter.aster.service.billing.impl;

import com.itxinfei.callcenter.aster.dbs.dao.billing.CallLineRateDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.service.billing.ILineRateService;
import com.itxinfei.callcenter.aster.service.support.BillingDurationCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Optional;

/**
 * 线路费率读取实现。
 *
 * <p>无匹配费率返回空，由调用方按「不计费」处理——宁可少扣不乱扣（docs/72 B1 口径）。</p>
 *
 * @author itxinfei（心飞为你飞）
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

    @Override
    public boolean create(CallLineRateDO rate) {
        CallcenterAssert.notNull(rate, CallcenterError.Business, "费率配置不能为空");
        CallcenterAssert.isTrue(Fc.isNotBlank(rate.getDimension()), CallcenterError.Business, "维度不能为空");
        CallcenterAssert.notNull(rate.getTargetId(), CallcenterError.Business, "对象ID不能为空");
        CallcenterAssert.isTrue(isNotNegative(rate.getConnectFeeFen()),
                CallcenterError.Business, "接通费不能为负");
        CallcenterAssert.isTrue(isNotNegative(rate.getPerMinuteFeeFen()),
                CallcenterError.Business, "每分钟费率不能为负");
        if (Fc.isNull(rate.getMinSeconds())) {
            rate.setMinSeconds(BillingDurationCalculator.DEFAULT_MIN_SECONDS);
        }
        if (Fc.isNull(rate.getRoundSeconds())) {
            rate.setRoundSeconds(BillingDurationCalculator.DEFAULT_ROUND_SECONDS);
        }
        CallcenterAssert.isTrue(rate.getRoundSeconds() > 0, CallcenterError.Business, "取整秒数必须为正");
        if (Fc.isNull(rate.getEnabled())) {
            rate.setEnabled(Boolean.TRUE);
        }
        boolean duplicated = callLineRateDao.getOne(Wrappers.getQueryWrapper()
                .eq(CallLineRateDO::getDimension, rate.getDimension())
                .eq(CallLineRateDO::getTargetId, rate.getTargetId())) != null;
        CallcenterAssert.notTrue(duplicated, CallcenterError.Business, "该对象已有费率配置，请直接编辑");
        return callLineRateDao.save(rate);
    }

    @Override
    public boolean update(CallLineRateDO rate) {
        CallcenterAssert.notNull(rate, CallcenterError.Business, "费率配置不能为空");
        CallcenterAssert.notNull(rate.getId(), CallcenterError.Business, "费率ID不能为空");
        CallLineRateDO existing = callLineRateDao.getById(rate.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "费率配置不存在");
        CallcenterAssert.isTrue(isNotNegative(rate.getConnectFeeFen()),
                CallcenterError.Business, "接通费不能为负");
        CallcenterAssert.isTrue(isNotNegative(rate.getPerMinuteFeeFen()),
                CallcenterError.Business, "每分钟费率不能为负");
        existing.setConnectFeeFen(zeroIfNull(rate.getConnectFeeFen()));
        existing.setPerMinuteFeeFen(zeroIfNull(rate.getPerMinuteFeeFen()));
        existing.setMinSeconds(Fc.isNull(rate.getMinSeconds())
                ? BillingDurationCalculator.DEFAULT_MIN_SECONDS : rate.getMinSeconds());
        existing.setRoundSeconds(Fc.isNull(rate.getRoundSeconds())
                ? BillingDurationCalculator.DEFAULT_ROUND_SECONDS : rate.getRoundSeconds());
        CallcenterAssert.isTrue(existing.getRoundSeconds() > 0, CallcenterError.Business, "取整秒数必须为正");
        if (!Fc.isNull(rate.getEnabled())) {
            existing.setEnabled(rate.getEnabled());
        }
        return callLineRateDao.updateById(existing);
    }

    @Override
    public boolean delete(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "费率ID不能为空");
        CallcenterAssert.notNull(callLineRateDao.getById(id), CallcenterError.Business, "费率配置不存在");
        return callLineRateDao.removeById(id);
    }

    @Override
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallLineRateDO existing = callLineRateDao.getById(id);
        CallcenterAssert.notNull(existing, CallcenterError.Business, "费率配置不存在");
        existing.setEnabled(enabled);
        return callLineRateDao.updateById(existing);
    }

    private boolean isNotNegative(Long value) {
        return Fc.isNull(value) || value >= 0L;
    }

    private long zeroIfNull(Long value) {
        return Fc.isNull(value) ? 0L : value;
    }
}
