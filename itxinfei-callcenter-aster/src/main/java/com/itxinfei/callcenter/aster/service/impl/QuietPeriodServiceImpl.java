package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.quiet.CallQuietPeriodDao;
import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;
import com.itxinfei.callcenter.aster.service.IQuietPeriodService;
import com.itxinfei.callcenter.aster.utils.TimeRangeUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 租户禁呼时段服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuietPeriodServiceImpl implements IQuietPeriodService {

    private final CallQuietPeriodDao callQuietPeriodDao;

    @Override
    public boolean isQuietNow(String tenantCode, LocalTime now) {
        return currentQuietPeriod(tenantCode, now).isPresent();
    }

    @Override
    public Optional<CallQuietPeriodVO> currentQuietPeriod(String tenantCode, LocalTime now) {
        List<CallQuietPeriodDO> periods = callQuietPeriodDao.listEnabled(tenantCode);
        if (periods.isEmpty()) {
            return Optional.empty();
        }
        for (CallQuietPeriodDO period : periods) {
            LocalTime start = TimeRangeUtil.parseTime(period.getStartTime());
            LocalTime end = TimeRangeUtil.parseTime(period.getEndTime());
            if (TimeRangeUtil.isInTimeRange(now, start, end)) {
                return Optional.of(toVO(period));
            }
        }
        return Optional.empty();
    }

    @Override
    public List<CallQuietPeriodVO> list() {
        String tenant = currentTenant();
        // 显式带租户：管理端查询与守卫判定用同一口径，避免多租户插件与显式条件打架
        return TenantBroker.noneAs(() -> callQuietPeriodDao.list(Wrappers.getQueryWrapper()
                        .eq(CallQuietPeriodDO::getTenantCode, tenant)
                        .orderBy(CallQuietPeriodDO::getStartTime, true)))
                .stream().map(this::toVO).toList();
    }

    /** DEC-17：出参只保留页面要用的列，基类内部字段（tenantCode/createOrg/deleteTime 等）不进响应。 */
    private CallQuietPeriodVO toVO(CallQuietPeriodDO row) {
        CallQuietPeriodVO vo = new CallQuietPeriodVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    @Override
    public boolean save(CallQuietPeriodDO period) {
        CallcenterAssert.notNull(period, CallcenterError.Business, "时段不能为空");
        normalize(period);
        period.setTenantCode(currentTenant());
        if (Fc.isNull(period.getEnabled())) {
            period.setEnabled(Boolean.TRUE);
        }
        return callQuietPeriodDao.save(period);
    }

    @Override
    public boolean updatePeriod(CallQuietPeriodDO period) {
        CallcenterAssert.notNull(period, CallcenterError.Business, "时段不能为空");
        CallcenterAssert.notNull(period.getId(), CallcenterError.Business, "时段ID不能为空");
        CallQuietPeriodDO existing = callQuietPeriodDao.getById(period.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "时段不存在");
        normalize(period);
        return callQuietPeriodDao.updateById(period);
    }

    @Override
    public boolean delete(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "时段ID不能为空");
        CallcenterAssert.notNull(callQuietPeriodDao.getById(id), CallcenterError.Business, "时段不存在");
        return callQuietPeriodDao.removeById(id);
    }

    @Override
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallQuietPeriodDO existing = callQuietPeriodDao.getById(id);
        CallcenterAssert.notNull(existing, CallcenterError.Business, "时段不存在");
        existing.setEnabled(enabled);
        return callQuietPeriodDao.updateById(existing);
    }

    /**
     * 时间口径统一成 HH:mm，起终点不能相同（相同等于全天或空集，没有业务含义）。
     */
    private void normalize(CallQuietPeriodDO period) {
        CallcenterAssert.notEmpty(period.getStartTime(), CallcenterError.Business, "起点不能为空");
        CallcenterAssert.notEmpty(period.getEndTime(), CallcenterError.Business, "终点不能为空");
        LocalTime start = TimeRangeUtil.parseTime(period.getStartTime());
        LocalTime end = TimeRangeUtil.parseTime(period.getEndTime());
        CallcenterAssert.notNull(start, CallcenterError.Business, "起点格式应为 HH:mm 或 HH:mm:ss");
        CallcenterAssert.notNull(end, CallcenterError.Business, "终点格式应为 HH:mm 或 HH:mm:ss");
        CallcenterAssert.notTrue(start.equals(end), CallcenterError.Business, "起点与终点不能相同");
        period.setStartTime(start.toString());
        period.setEndTime(end.toString());
    }

    private String currentTenant() {
        return Fc.toStr(TenantContextHolder.getTenantCode(), TenantConstant.DEFAULT_TENANT_CODE);
    }
}

