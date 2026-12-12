package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.schedule.CallScheduleDao;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleMatcherTest {

    @Mock
    private CallScheduleDao callScheduleDao;

    private ScheduleMatcher matcher;

    @BeforeEach
    void setUp() {
        matcher = new ScheduleMatcher(callScheduleDao);
    }

    @Test
    void nullScheduleIdMeansAlwaysActive() {
        assertTrue(matcher.isActive(null, LocalDateTime.of(2026, 11, 25, 10, 0)));
    }

    @Test
    void missingOrDisabledScheduleIsInactive() {
        when(callScheduleDao.getById(1L)).thenReturn(null);
        assertFalse(matcher.isActive(1L, LocalDateTime.of(2026, 11, 25, 10, 0)));

        CallScheduleDO disabled = new CallScheduleDO().setEnabled(false);
        when(callScheduleDao.getById(2L)).thenReturn(disabled);
        assertFalse(matcher.isActive(2L, LocalDateTime.of(2026, 11, 25, 10, 0)));
    }

    @Test
    void dateRangeWorkCycleAndTimeWindowAreEnforced() {
        CallScheduleDO schedule = baseSchedule()
                .setStartDay("2026-11-01")
                .setEndDay("2026-11-30")
                .setWorkCycle("1,2,3,4,5")
                .setStartTime("09:00")
                .setEndTime("18:00");
        when(callScheduleDao.getById(3L)).thenReturn(schedule);

        assertTrue(matcher.isActive(3L, LocalDateTime.of(2026, 11, 25, 10, 0)));
        assertFalse(matcher.isActive(3L, LocalDateTime.of(2026, 11, 21, 10, 0)), "周六不在工作周期");
        assertFalse(matcher.isActive(3L, LocalDateTime.of(2026, 10, 31, 10, 0)), "开始日期之前");
        assertFalse(matcher.isActive(3L, LocalDateTime.of(2026, 12, 1, 10, 0)), "结束日期之后");
        assertFalse(matcher.isActive(3L, LocalDateTime.of(2026, 11, 25, 8, 59)), "开始时间之前");
        assertFalse(matcher.isActive(3L, LocalDateTime.of(2026, 11, 25, 18, 1)), "结束时间之后");
    }

    @Test
    void timeWindowIsInclusiveAtBothEnds() {
        CallScheduleDO schedule = baseSchedule()
                .setStartTime("09:00")
                .setEndTime("18:00");
        when(callScheduleDao.getById(4L)).thenReturn(schedule);

        assertTrue(matcher.isActive(4L, LocalDateTime.of(2026, 11, 25, 9, 0)));
        assertTrue(matcher.isActive(4L, LocalDateTime.of(2026, 11, 25, 18, 0)));
    }

    @Test
    void twentyFourHourEndTimeIsHandledAsEndOfDay() {
        CallScheduleDO schedule = baseSchedule()
                .setStartTime("09:00")
                .setEndTime("24:00");
        when(callScheduleDao.getById(5L)).thenReturn(schedule);

        assertTrue(matcher.isActive(5L, LocalDateTime.of(2026, 11, 25, 23, 59)));
    }

    @Test
    void blankDateAndTimeFieldsMeanNoRestriction() {
        CallScheduleDO schedule = baseSchedule();
        when(callScheduleDao.getById(6L)).thenReturn(schedule);

        assertTrue(matcher.isActive(6L, LocalDateTime.of(2026, 11, 25, 3, 0)));
    }

    private CallScheduleDO baseSchedule() {
        return new CallScheduleDO().setEnabled(true);
    }
}
