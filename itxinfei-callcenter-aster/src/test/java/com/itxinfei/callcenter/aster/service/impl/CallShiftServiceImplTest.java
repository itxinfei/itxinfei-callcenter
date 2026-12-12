package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallShiftDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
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
 * 班次服务：时间格式归一化、名称唯一、跨天允许、被排班引用时禁止删除。
 *
 * <p>班次是排班的模板，时间口径错了整张排班表都会跟着错，这里把格式与边界钉住。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallShiftServiceImplTest {

    @Mock
    private CallShiftDao callShiftDao;
    @Mock
    private CallSeatScheduleDao callSeatScheduleDao;

    private CallShiftServiceImpl service;

    @BeforeEach
    void setUp() {
        service = Mockito.spy(new CallShiftServiceImpl(callShiftDao, callSeatScheduleDao));
    }

    // ---------------- create ----------------

    @Test
    void createFillsEnabledDefaultAndNormalizesTime() {
        doReturn(true).when(service).save(any(CallShiftDO.class));

        assertTrue(service.create(shiftForm()));

        ArgumentCaptor<CallShiftDO> captor = ArgumentCaptor.forClass(CallShiftDO.class);
        verify(service).save(captor.capture());
        assertEquals(Boolean.TRUE, captor.getValue().getEnabled());
        assertEquals("09:00:00", captor.getValue().getStartTime());
        assertEquals("18:00:00", captor.getValue().getEndTime());
    }

    @Test
    void createAcceptsHourMinuteSecondFormAsIs() {
        doReturn(true).when(service).save(any(CallShiftDO.class));

        assertTrue(service.create(shiftForm().setStartTime("09:00:30")));

        ArgumentCaptor<CallShiftDO> captor = ArgumentCaptor.forClass(CallShiftDO.class);
        verify(service).save(captor.capture());
        assertEquals("09:00:30", captor.getValue().getStartTime());
    }

    @Test
    void createRejectsBlankName() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(shiftForm().setName("  ")));

        assertEquals("班次名称不能为空", exception.getMessage());
        verifyNoInteractions(callShiftDao);
    }

    @Test
    void createRejectsDuplicateName() {
        when(callShiftDao.existsName("早班", null)).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(shiftForm()));

        assertEquals("班次名称已存在", exception.getMessage());
        verify(service, never()).save(any());
    }

    @Test
    void createRejectsInvalidTimeFormat() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(shiftForm().setStartTime("9:00")));

        assertTrue(exception.getMessage().contains("格式应为 HH:mm 或 HH:mm:ss"), exception.getMessage());
    }

    @Test
    void createRejectsMissingTime() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(shiftForm().setEndTime(null)));

        assertEquals("结束时间不能为空", exception.getMessage());
    }

    /** 起止相同没有意义（零时长），直接拒绝 */
    @Test
    void createRejectsEqualStartAndEnd() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(shiftForm().setEndTime("09:00")));

        assertEquals("开始时间与结束时间不能相同", exception.getMessage());
    }

    /** 跨天夜班是真实场景：22:00-06:00，必须放行并原样存储 */
    @Test
    void createAllowsCrossDayShift() {
        doReturn(true).when(service).save(any(CallShiftDO.class));

        assertTrue(service.create(shiftForm().setName("夜班").setStartTime("22:00").setEndTime("06:00")));

        ArgumentCaptor<CallShiftDO> captor = ArgumentCaptor.forClass(CallShiftDO.class);
        verify(service).save(captor.capture());
        assertEquals("22:00:00", captor.getValue().getStartTime());
        assertEquals("06:00:00", captor.getValue().getEndTime());
    }

    // ---------------- updateShift ----------------

    @Test
    void updateShiftRequiresId() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.updateShift(shiftForm()));

        assertEquals("班次ID不能为空", exception.getMessage());
    }

    @Test
    void updateShiftRejectsMissingRecord() {
        doReturn(null).when(service).getById(1L);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.updateShift(shiftForm().setId(1L)));

        assertEquals("班次不存在", exception.getMessage());
    }

    // ---------------- delete ----------------

    @Test
    void deleteRejectsShiftReferencedBySchedule() {
        doReturn(shiftForm().setId(1L)).when(service).getById(1L);
        when(callSeatScheduleDao.countByShift(1L)).thenReturn(1L);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.delete(1L));

        assertEquals("班次仍被排班引用，请先调整相关排班", exception.getMessage());
        verify(service, never()).removeById(any());
    }

    @Test
    void deleteRemovesUnusedShift() {
        doReturn(shiftForm().setId(1L)).when(service).getById(1L);
        when(callSeatScheduleDao.countByShift(1L)).thenReturn(0L);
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

    private static CallShiftDO shiftForm() {
        return new CallShiftDO()
                .setName("早班")
                .setStartTime("09:00")
                .setEndTime("18:00");
    }
}
