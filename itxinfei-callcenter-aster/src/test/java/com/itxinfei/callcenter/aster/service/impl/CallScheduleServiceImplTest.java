package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.ScheduleTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.schedule.CallScheduleDao;
import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.platform.exception.CallcenterException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 日程服务：时间格式、生效周期、指定时间类型的日期区间校验。
 *
 * <p>日程决定路由和技能组在什么时段生效。格式解析失败若被吞掉，
 * 线上表现是「配置看起来没问题但电话不按预期走」；这里把口径钉住。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallScheduleServiceImplTest {

    @Mock
    private CallScheduleDao callScheduleDao;
    @Mock
    private CallRouteDao callRouteDao;

    private CallScheduleServiceImpl service;

    @BeforeEach
    void setUp() {
        service = Mockito.spy(new CallScheduleServiceImpl(callScheduleDao, callRouteDao));
    }

    // ---------------- create ----------------

    @Test
    void createFillsDefaultsAndNormalizesTimeText() {
        doReturn(true).when(service).save(any(CallScheduleDO.class));

        assertTrue(service.create(scheduleForm()));

        ArgumentCaptor<CallScheduleDO> captor = ArgumentCaptor.forClass(CallScheduleDO.class);
        verify(service).save(captor.capture());
        CallScheduleDO saved = captor.getValue();
        assertEquals(Integer.valueOf(0), saved.getLevel());
        assertEquals(ScheduleTypeEnum.RELATIVE, saved.getType());
        assertEquals(Boolean.TRUE, saved.getEnabled());
        assertEquals("1,2,3,4,5", saved.getWorkCycle());
        assertEquals("09:00:00", saved.getStartTime());
        assertEquals("18:00:00", saved.getEndTime());
    }

    @Test
    void createAcceptsHourMinuteSecondFormAsIs() {
        doReturn(true).when(service).save(any(CallScheduleDO.class));
        CallScheduleDO form = scheduleForm().setStartTime("09:00:30").setEndTime("18:00:00");

        assertTrue(service.create(form));

        ArgumentCaptor<CallScheduleDO> captor = ArgumentCaptor.forClass(CallScheduleDO.class);
        verify(service).save(captor.capture());
        assertEquals("09:00:30", captor.getValue().getStartTime());
    }

    @Test
    void createRejectsBlankName() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setName("  ")));

        assertEquals("日程名称不能为空", exception.getMessage());
        verifyNoInteractions(callScheduleDao);
    }

    @Test
    void createRejectsDuplicateName() {
        when(callScheduleDao.existsName("工作时间", null)).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm()));

        assertEquals("日程名称已存在", exception.getMessage());
        verify(service, never()).save(any());
    }

    @Test
    void createRejectsLevelOutOfRange() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setLevel(11)));

        assertEquals("优先级需在 0-10 之间", exception.getMessage());
    }

    /** 周期按升序落库：展示和匹配都依赖这个稳定顺序 */
    @Test
    void workCycleIsSorted() {
        doReturn(true).when(service).save(any(CallScheduleDO.class));

        service.create(scheduleForm().setWorkCycle("5,1,3"));

        ArgumentCaptor<CallScheduleDO> captor = ArgumentCaptor.forClass(CallScheduleDO.class);
        verify(service).save(captor.capture());
        assertEquals("1,3,5", captor.getValue().getWorkCycle());
    }

    /** 同一周几写两次直接拒绝：静默去重会让排班表和坐席理解不一致 */
    @Test
    void createRejectsDuplicateWorkCycleDay() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setWorkCycle("1,1")));

        assertEquals("生效周期存在重复日期：1", exception.getMessage());
    }

    @Test
    void createRejectsWorkCycleOutOfRangeToken() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setWorkCycle("1,8")));

        assertEquals("生效周期只能是 1-7（周一至周日）：8", exception.getMessage());
    }

    @Test
    void fixedTypeRequiresDateRange() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setType(ScheduleTypeEnum.FIXED)));

        assertEquals("开始日期不能为空", exception.getMessage());
    }

    @Test
    void fixedTypeRejectsEndBeforeStart() {
        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(scheduleForm()
                .setType(ScheduleTypeEnum.FIXED)
                .setStartDay("2026-11-10")
                .setEndDay("2026-11-01")));

        assertEquals("结束日期不能早于开始日期", exception.getMessage());
    }

    @Test
    void relativeTypeStillValidatesDateOrderWhenBothGiven() {
        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(scheduleForm()
                .setType(ScheduleTypeEnum.RELATIVE)
                .setStartDay("2026-11-10")
                .setEndDay("2026-11-01")));

        assertEquals("结束日期不能早于开始日期", exception.getMessage());
    }

    @Test
    void createRejectsInvalidDateFormat() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setStartDay("2026/11/01")));

        assertTrue(exception.getMessage().contains("格式应为 yyyy-MM-dd"), exception.getMessage());
    }

    @Test
    void createRejectsInvalidTimeFormat() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setStartTime("9:00")));

        assertTrue(exception.getMessage().contains("格式应为 HH:mm 或 HH:mm:ss"), exception.getMessage());
    }

    @Test
    void createRejectsEndNotAfterStart() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm().setStartTime("09:00").setEndTime("08:00")));

        assertEquals("结束时间必须晚于开始时间（不支持跨天，跨天请拆成两段）", exception.getMessage());
    }

    // ---------------- updateSchedule ----------------

    @Test
    void updateScheduleRequiresId() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.updateSchedule(scheduleForm()));

        assertEquals("日程ID不能为空", exception.getMessage());
    }

    @Test
    void updateScheduleRejectsMissingRecord() {
        doReturn(null).when(service).getById(1L);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.updateSchedule(scheduleForm().setId(1L)));

        assertEquals("日程不存在", exception.getMessage());
    }

    // ---------------- delete ----------------

    @Test
    void deleteRejectsScheduleReferencedByRoute() {
        doReturn(scheduleForm().setId(1L)).when(service).getById(1L);
        when(callRouteDao.existsSchedule(1L)).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.delete(1L));

        assertEquals("日程仍被路由引用，请先解除路由上的日程或删除该路由", exception.getMessage());
        verify(service, never()).removeById(any());
    }

    @Test
    void deleteRemovesUnusedSchedule() {
        doReturn(scheduleForm().setId(1L)).when(service).getById(1L);
        when(callRouteDao.existsSchedule(1L)).thenReturn(false);
        doReturn(true).when(service).removeById(1L);

        assertTrue(service.delete(1L));

        verify(service).removeById(1L);
    }

    // ---------------- changeEnabled ----------------

    @Test
    void changeEnabledRejectsNull() {
        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.changeEnabled(1L, null));

        assertEquals("启用状态不能为空", exception.getMessage());
        verify(service, never()).getById(any());
    }

    // ---------------- helpers ----------------

    private static CallScheduleDO scheduleForm() {
        return new CallScheduleDO()
                .setName("工作时间")
                .setStartTime("09:00")
                .setEndTime("18:00");
    }
}
