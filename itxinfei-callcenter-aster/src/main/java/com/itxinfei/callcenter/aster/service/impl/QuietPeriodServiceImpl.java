package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.quiet.CallQuietPeriodDao;
import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import com.itxinfei.callcenter.aster.service.IQuietPeriodService;
import com.itxinfei.callcenter.aster.utils.TimeRangeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 租户禁呼时段服务实现
 *
 * @author itxinfei
 */
@Service
@RequiredArgsConstructor
public class QuietPeriodServiceImpl implements IQuietPeriodService {

    private final CallQuietPeriodDao callQuietPeriodDao;

    @Override
    public boolean isQuietNow(String tenantCode, LocalTime now) {
        return currentQuietPeriod(tenantCode, now).isPresent();
    }

    @Override
    public Optional<CallQuietPeriodDO> currentQuietPeriod(String tenantCode, LocalTime now) {
        List<CallQuietPeriodDO> periods = callQuietPeriodDao.listEnabled(tenantCode);
        if (periods.isEmpty()) {
            return Optional.empty();
        }
        for (CallQuietPeriodDO period : periods) {
            LocalTime start = TimeRangeUtil.parseTime(period.getStartTime());
            LocalTime end = TimeRangeUtil.parseTime(period.getEndTime());
            if (TimeRangeUtil.isInTimeRange(now, start, end)) {
                return Optional.of(period);
            }
        }
        return Optional.empty();
    }
}
