package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskCallDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskLineDao;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundStatsMapper;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundTaskAdminMapper;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundCallbackPhoneVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPhoneImportVO;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预约回拨建号与整批预约时间导入。
 *
 * <p>「客户说下午再打」要能落任务并到点才被呼出，这里钉住三件事：
 * 号码归一化、预约时间校验、同号码不重复建。</p>
 */
@ExtendWith(MockitoExtension.class)
class OutboundCallbackServiceTest {

    private static final Long TASK_ID = 1L;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Mock
    private OutTaskCallDao outTaskCallDao;
    @Mock
    private OutTaskDao outTaskDao;
    @Mock
    private CallTrunkDao callTrunkDao;
    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private OutboundStatsMapper outboundStatsMapper;
    @Mock
    private OutboundTaskAdminMapper outboundTaskAdminMapper;
    @Mock
    private OutTaskLineDao outTaskLineDao;
    @Mock
    private CallDncDao callDncDao;

    @Spy
    @InjectMocks
    private OutboundTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        doReturn(List.of()).when(outTaskLineDao).listLineIds(anyLong());
    }

    @Test
    void callbackCreatesOnePendingCallWithScheduledTime() {
        disabledTask();
        when(outTaskCallDao.getOne(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(null);
        when(outTaskCallDao.save(any())).thenReturn(true);

        boolean saved = service.addCallbackPhone(TASK_ID,
                callback("+8613800138000", LocalDateTime.now().plusDays(1)));

        assertTrue(saved);
        ArgumentCaptor<OutTaskCallDO> captor = ArgumentCaptor.forClass(OutTaskCallDO.class);
        verify(outTaskCallDao).save(captor.capture());
        OutTaskCallDO call = captor.getValue();
        assertEquals(TASK_ID, call.getTaskId());
        assertEquals("13800138000", call.getPhone());
        assertEquals(OutCallStatusEnum.UN_PLAYING.getValue(), call.getStatus());
        assertEquals(0, call.getCount());
        assertFalse(call.getNextCallTime() == null);
    }

    @Test
    void callbackReschedulesExistingNumberInsteadOfCreatingAnother() {
        disabledTask();
        OutTaskCallDO exist = new OutTaskCallDO();
        exist.setId(9L);
        exist.setNextCallTime(LocalDateTime.now().plusHours(1));
        when(outTaskCallDao.getOne(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(exist);
        when(outTaskCallDao.updateById(exist)).thenReturn(true);
        LocalDateTime expected = LocalDateTime.now().plusDays(2).withSecond(0).withNano(0);

        boolean saved = service.addCallbackPhone(TASK_ID,
                callback("13800138000", expected));

        assertTrue(saved);
        assertEquals(expected, exist.getNextCallTime());
        verify(outTaskCallDao, never()).save(any());
    }

    @Test
    void callbackRejectedWhileTaskRunning() {
        runningTask();

        assertThrows(CallcenterException.class, () -> service.addCallbackPhone(TASK_ID,
                callback("13800138000", LocalDateTime.now().plusDays(1))));
    }

    @Test
    void callbackRejectedWhenTimeIsInThePast() {
        disabledTask();

        assertThrows(CallcenterException.class, () -> service.addCallbackPhone(TASK_ID,
                callback("13800138000", LocalDateTime.now().minusDays(1))));
    }

    @Test
    void callbackRejectedWhenTimeTooFarAway() {
        disabledTask();

        assertThrows(CallcenterException.class, () -> service.addCallbackPhone(TASK_ID,
                callback("13800138000", LocalDateTime.now().plusDays(365))));
    }

    @Test
    void importAppliesSharedCallbackTimeToEveryPhone() {
        disabledTask();
        when(outTaskCallDao.saveBatch(any())).thenReturn(true);
        // DNC 禁呼预检：导入测试无禁呼数据，放行全部号码
        when(callDncDao.listEnabledPhones(any())).thenReturn(java.util.Set.of());

        OutboundPhoneImportVO request = new OutboundPhoneImportVO();
        request.setPhones("13800138000\n13900139000");
        request.setNextCallTime(LocalDateTime.now().plusDays(1).format(HH_MM));

        com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundImportResultVO result =
                service.importPhones(TASK_ID, request);

        assertEquals(2, result.getImported());
        ArgumentCaptor<List<OutTaskCallDO>> captor = ArgumentCaptor.forClass(List.class);
        verify(outTaskCallDao).saveBatch(captor.capture());
        for (OutTaskCallDO call : captor.getValue()) {
            assertFalse(call.getNextCallTime() == null);
        }
    }

    private static OutboundCallbackPhoneVO callback(String phone, LocalDateTime when) {
        OutboundCallbackPhoneVO request = new OutboundCallbackPhoneVO();
        request.setPhone(phone);
        request.setNextCallTime(when.format(HH_MM));
        return request;
    }

    private void disabledTask() {
        OutTaskDO task = new OutTaskDO();
        task.setId(TASK_ID);
        task.setName("预约回拨任务");
        task.setStatus(TaskStatusEnum.DISABLE);
        task.setLineId("trunk_1");
        doReturn(task).when(service).getById(TASK_ID);
    }

    private void runningTask() {
        OutTaskDO task = new OutTaskDO();
        task.setId(TASK_ID);
        task.setName("进行中任务");
        task.setStatus(TaskStatusEnum.ENABLE);
        task.setLineId("trunk_1");
        doReturn(task).when(service).getById(TASK_ID);
    }
}
