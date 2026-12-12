package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallShiftDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallSeatMapper;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallShiftMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatScheduleDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatScheduleQueryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.time.LocalDate;
import java.util.List;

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
 * 排班服务：坐席/班次校验、同坐席同日唯一、列表展示字段组装。
 *
 * <p>「一个坐席一天只能有一个班次」是排班表的基本约束，重复数据会让
 * 工时统计和 Asterisk 就绪判断互相矛盾，这里把这条口径钉住。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallSeatScheduleServiceImplTest {

    private static final LocalDate WORK_DATE = LocalDate.of(2026, 12, 10);

    @Mock
    private CallSeatScheduleDao callSeatScheduleDao;
    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private CallShiftDao callShiftDao;
    @Mock
    private CallSeatMapper callSeatMapper;
    @Mock
    private CallShiftMapper callShiftMapper;

    private CallSeatScheduleServiceImpl service;

    @BeforeEach
    void setUp() {
        service = Mockito.spy(new CallSeatScheduleServiceImpl(callSeatScheduleDao, callSeatDao, callShiftDao));
    }

    // ---------------- create ----------------

    @Test
    void createRejectsMissingSeat() {
        when(callSeatDao.getById(1L)).thenReturn(null);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm()));

        assertEquals("坐席不存在", exception.getMessage());
        verify(service, never()).save(any());
    }

    @Test
    void createRejectsMissingShift() {
        when(callSeatDao.getById(1L)).thenReturn(seat());
        when(callShiftDao.getById(2L)).thenReturn(null);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm()));

        assertEquals("班次不存在", exception.getMessage());
        verify(service, never()).save(any());
    }

    /** 停用的班次不能用于排班，否则排班表会挂着一个永不生效的班次 */
    @Test
    void createRejectsDisabledShift() {
        when(callSeatDao.getById(1L)).thenReturn(seat());
        when(callShiftDao.getById(2L)).thenReturn(shift().setEnabled(Boolean.FALSE));

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm()));

        assertEquals("班次已停用，不能用于排班", exception.getMessage());
        verify(service, never()).save(any());
    }

    @Test
    void createRejectsDuplicateSeatDate() {
        when(callSeatDao.getById(1L)).thenReturn(seat());
        when(callShiftDao.getById(2L)).thenReturn(shift());
        when(callSeatScheduleDao.existsSeatDate(1L, WORK_DATE, null)).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.create(scheduleForm()));

        assertEquals("该坐席当天已有排班", exception.getMessage());
        verify(service, never()).save(any());
    }

    @Test
    void createSavesWhenValid() {
        when(callSeatDao.getById(1L)).thenReturn(seat());
        when(callShiftDao.getById(2L)).thenReturn(shift());
        when(callSeatScheduleDao.existsSeatDate(1L, WORK_DATE, null)).thenReturn(false);
        doReturn(true).when(service).save(any(CallSeatScheduleDO.class));

        assertTrue(service.create(scheduleForm()));

        verify(service).save(any(CallSeatScheduleDO.class));
    }

    // ---------------- updateSchedule ----------------

    @Test
    void updateScheduleRequiresId() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.updateSchedule(scheduleForm()));

        assertEquals("排班ID不能为空", exception.getMessage());
    }

    @Test
    void updateScheduleRejectsMissingRecord() {
        doReturn(null).when(service).getById(9L);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.updateSchedule(scheduleForm().setId(9L)));

        assertEquals("排班不存在", exception.getMessage());
    }

    /** 编辑时排除自身再判重，否则改个备注也会撞「已有排班」 */
    @Test
    void updateScheduleExcludesSelfWhenCheckingDuplicate() {
        doReturn(scheduleForm().setId(9L)).when(service).getById(9L);
        when(callSeatDao.getById(1L)).thenReturn(seat());
        when(callShiftDao.getById(2L)).thenReturn(shift());
        when(callSeatScheduleDao.existsSeatDate(1L, WORK_DATE, 9L)).thenReturn(false);
        doReturn(true).when(service).updateById(any(CallSeatScheduleDO.class));

        assertTrue(service.updateSchedule(scheduleForm().setId(9L)));

        verify(callSeatScheduleDao).existsSeatDate(1L, WORK_DATE, 9L);
    }

    // ---------------- delete ----------------

    @Test
    void deleteRejectsMissingRecord() {
        doReturn(null).when(service).getById(9L);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.delete(9L));

        assertEquals("排班不存在", exception.getMessage());
        verify(service, never()).removeById(any());
    }

    // ---------------- page ----------------

    @Test
    void pageAssemblesSeatAndShiftDisplayFields() {
        when(callSeatScheduleDao.page(any(SeatScheduleQueryVO.class)))
                .thenReturn(Pg.of(1L, List.of(scheduleForm().setId(3L))));
        when(callSeatDao.getMapper()).thenReturn(callSeatMapper);
        when(callSeatMapper.selectListByQuery(any())).thenReturn(List.of(seat()));
        when(callShiftDao.getMapper()).thenReturn(callShiftMapper);
        when(callShiftMapper.selectListByQuery(any())).thenReturn(List.of(shift()));

        Pg<SeatSchedulePageVO> result = service.page(new SeatScheduleQueryVO());

        assertEquals(1L, result.getTotal());
        SeatSchedulePageVO row = result.getList().get(0);
        assertEquals("张三", row.getSeatName());
        assertEquals("A001", row.getSeatNo());
        assertEquals("8001", row.getExtension());
        assertEquals("早班", row.getShiftName());
        assertEquals("09:00:00", row.getStartTime());
        assertEquals("18:00:00", row.getEndTime());
        assertEquals(WORK_DATE, row.getWorkDate());
    }

    /** 空页直接返回空列表，不再去查坐席与班次 */
    @Test
    void pageEmptyDoesNotQueryRelations() {
        when(callSeatScheduleDao.page(any(SeatScheduleQueryVO.class))).thenReturn(Pg.of(0L, List.of()));

        Pg<SeatSchedulePageVO> result = service.page(new SeatScheduleQueryVO());

        assertEquals(0L, result.getTotal());
        assertTrue(result.getList().isEmpty());
        verifyNoInteractions(callSeatMapper);
        verifyNoInteractions(callShiftMapper);
    }

    // ---------------- helpers ----------------

    private static CallSeatScheduleDO scheduleForm() {
        return new CallSeatScheduleDO()
                .setSeatId(1L)
                .setShiftId(2L)
                .setWorkDate(WORK_DATE);
    }

    private static CallSeatDO seat() {
        return new CallSeatDO().setId(1L).setName("张三").setSeatNo("A001").setExtension("8001");
    }

    private static CallShiftDO shift() {
        return new CallShiftDO().setId(2L).setName("早班")
                .setStartTime("09:00:00").setEndTime("18:00:00")
                .setEnabled(Boolean.TRUE);
    }
}
