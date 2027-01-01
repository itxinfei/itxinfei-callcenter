package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.quiet.CallQuietPeriodDao;
import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import com.itxinfei.callcenter.aster.pojo.vo.quiet.CallQuietPeriodVO;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 禁呼时段判定：未配置不拦、跨零点区间、多段命中。
 *
 * @author itxinfei（心飞为你飞）
 */
class QuietPeriodServiceImplTest {

    private final CallQuietPeriodDao dao = mock(CallQuietPeriodDao.class);
    private final QuietPeriodServiceImpl service = new QuietPeriodServiceImpl(dao);

    @Test
    void noConfiguredPeriodNeverBlocks() {
        when(dao.listEnabled(any())).thenReturn(List.of());

        assertFalse(service.isQuietNow("000001", LocalTime.of(23, 30)));
    }

    @Test
    void blocksInsidePlainRangeAndAtBothEnds() {
        when(dao.listEnabled(any())).thenReturn(List.of(period("21:00", "09:00")));

        // 跨零点区间：23:30 与 08:59 都在禁呼内
        assertTrue(service.isQuietNow("000001", LocalTime.of(23, 30)));
        assertTrue(service.isQuietNow("000001", LocalTime.of(8, 59)));
        // 09:00 是闭区间终点，仍算禁呼
        assertTrue(service.isQuietNow("000001", LocalTime.of(9, 0)));
        Optional<CallQuietPeriodVO> hit = service.currentQuietPeriod("000001", LocalTime.of(3, 0));
        assertTrue(hit.isPresent());
    }

    @Test
    void allowsOutsideRange() {
        when(dao.listEnabled(any())).thenReturn(List.of(period("21:00", "09:00")));

        assertFalse(service.isQuietNow("000001", LocalTime.of(12, 0)));
        assertFalse(service.currentQuietPeriod("000001", LocalTime.of(20, 59)).isPresent());
    }

    @Test
    void multiplePeriodsMatchAny() {
        when(dao.listEnabled(any())).thenReturn(List.of(
                period("21:00", "09:00"),
                period("12:00", "13:00")));

        assertTrue(service.isQuietNow("000001", LocalTime.of(12, 30)));
    }

    private static CallQuietPeriodDO period(String start, String end) {
        return new CallQuietPeriodDO().setStartTime(start).setEndTime(end).setEnabled(Boolean.TRUE);
    }
}
