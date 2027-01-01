package com.itxinfei.callcenter.aster.service.support;

import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.dbs.dao.customer.CallCustomerDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallTicketDao;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallTicketLogDao;
import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketLogDO;
import com.itxinfei.callcenter.aster.service.INotifyService;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工单闭环单测：建单挂客户档案、派单/认领/关闭发通知、SLA 超时催办。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class CallTicketServiceNotifyTest {

    @Mock
    private CallTicketDao ticketDao;
    @Mock
    private CallTicketLogDao logDao;
    @Mock
    private ScreenPopService screenPopService;
    @Mock
    private CallSeatDao seatDao;
    @Mock
    private CallSeatSkillDao seatSkillDao;
    @Mock
    private INotifyService notifyService;
    @Mock
    private CallCustomerDao customerDao;
    @InjectMocks
    private CallTicketService service;

    @Test
    void detailMissingTicketRaisesBusinessNotSystemError() {
        // D-T12-02：详情查不到工单必须返回 Business(300)，不能是 IllegalStateException → 500「系统繁忙」
        when(ticketDao.getById(999L)).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.detail(999L));

        assertEquals(CallcenterError.Business.getCode(), ex.getCode());
        assertEquals("工单不存在", ex.getMessage());
    }

    @Test
    void createBindsCustomerByPhone() {
        when(customerDao.getByPhone("13800000000"))
                .thenReturn(new CallCustomerDO().setId(9L));
        CallTicketDO form = new CallTicketDO();
        form.setTitle("回访");
        form.setPhone("13800000000");
        service.create(form, 1L);

        ArgumentCaptor<CallTicketDO> captor = ArgumentCaptor.forClass(CallTicketDO.class);
        verify(ticketDao).save(captor.capture());
        assertEquals(9L, captor.getValue().getCustomerId());
        assertNotNull(captor.getValue().getDeadline());
        assertNotNull(captor.getValue().getTicketNo());
        verify(logDao).save(any());
    }

    @Test
    void createPrefersExplicitCustomerId() {
        CallTicketDO form = new CallTicketDO();
        form.setTitle("回访");
        form.setPhone("13800000000");
        form.setCustomerId(5L);
        service.create(form, 1L);

        ArgumentCaptor<CallTicketDO> captor = ArgumentCaptor.forClass(CallTicketDO.class);
        verify(ticketDao).save(captor.capture());
        assertEquals(5L, captor.getValue().getCustomerId());
        // 显式指定了就不用再查档案
        verify(customerDao, never()).getByPhone(any());
    }

    @Test
    void assignNotifiesAssignee() {
        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_PENDING,
                8L, null));
        service.assign(1L, 8L, 1L);
        verify(notifyService).send(eq(8L), eq(INotifyService.TYPE_ASSIGN),
                contains("派给你"), any(), eq(1L));
    }

    @Test
    void assignGroupNotifiesGroupMembers() {
        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_PENDING,
                null, 7L));
        when(seatSkillDao.listBySkill(7L)).thenReturn(List.of(
                new CallSeatSkillDO().setSeatId(11L),
                new CallSeatSkillDO().setSeatId(12L)));
        when(seatDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of(
                new CallSeatDO().setId(11L).setUserId(21L),
                new CallSeatDO().setId(12L)));
        service.assignGroup(1L, 7L, 1L);
        verify(notifyService).sendToUsers(eq(List.of(21L)), eq(INotifyService.TYPE_GROUP_CLAIM),
                contains("待认领"), any(), eq(1L));
    }

    @Test
    void handleClaimNotifiesCreator() {
        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_PENDING,
                null, 7L).setCreator(5L));
        // 操作人没绑坐席，组内校验放行（既有口径）
        when(seatDao.listByUserId(9L)).thenReturn(List.of());
        service.handle(1L, "认领处理", 9L);
        verify(notifyService).send(eq(5L), eq(INotifyService.TYPE_CLAIMED),
                contains("被认领"), any(), eq(1L));
    }

    @Test
    void closeNotifiesCreatorWhenOtherOperator() {
        when(ticketDao.getById(1L)).thenReturn(
                ticket(1L, CallTicketService.STATUS_HANDLING, 8L, null).setCreator(5L));
        service.close(1L, "已回访解决", 9L);
        verify(notifyService).send(eq(5L), eq(INotifyService.TYPE_CLOSED),
                contains("已关闭"), any(), eq(1L));
    }

    @Test
    void closeSelfDoesNotNotify() {
        when(ticketDao.getById(1L)).thenReturn(
                ticket(1L, CallTicketService.STATUS_HANDLING, 5L, null).setCreator(5L));
        service.close(1L, "已处理", 5L);
        verify(notifyService, never()).send(anyLong(), any(Integer.class),
                any(), any(), anyLong());
    }

    @Test
    void cancelMarksTicketAsCancelledAndWritesLog() {
        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_PENDING, null, null));
        service.cancel(1L, "重复建单", 9L);

        ArgumentCaptor<CallTicketDO> captor = ArgumentCaptor.forClass(CallTicketDO.class);
        verify(ticketDao).updateById(captor.capture());
        assertEquals(Integer.valueOf(CallTicketService.STATUS_CANCELLED), captor.getValue().getStatus());
        ArgumentCaptor<CallTicketLogDO> logCaptor = ArgumentCaptor.forClass(CallTicketLogDO.class);
        verify(logDao).save(logCaptor.capture());
        assertEquals("cancel", logCaptor.getValue().getAction());
        assertEquals(Integer.valueOf(CallTicketService.STATUS_CANCELLED), logCaptor.getValue().getToStatus());
        assertEquals("重复建单", logCaptor.getValue().getRemark());
    }

    @Test
    void cancelRejectsClosedOrAlreadyCancelledTicket() {
        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_CLOSED, null, null));
        CallcenterException closedEx = assertThrows(CallcenterException.class,
                () -> service.cancel(1L, "作废", 9L));
        assertEquals(CallcenterError.Business.getCode(), closedEx.getCode());

        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_CANCELLED, null, null));
        CallcenterException cancelledEx = assertThrows(CallcenterException.class,
                () -> service.cancel(1L, "再作废", 9L));
        assertEquals(CallcenterError.Business.getCode(), cancelledEx.getCode());
        verify(ticketDao, never()).updateById(any());
    }

    @Test
    void cancelledTicketCannotBeAssignedOrClosed() {
        when(ticketDao.getById(1L)).thenReturn(ticket(1L, CallTicketService.STATUS_CANCELLED, null, null));

        CallcenterException assignEx = assertThrows(CallcenterException.class,
                () -> service.assign(1L, 8L, 9L));
        assertEquals(CallcenterError.Business.getCode(), assignEx.getCode());
        CallcenterException closeEx = assertThrows(CallcenterException.class,
                () -> service.close(1L, "补关", 9L));
        assertEquals(CallcenterError.Business.getCode(), closeEx.getCode());
        verify(ticketDao, never()).updateById(any());
    }

    @Test
    void scanOverdueNotifiesAssignee() {
        CallTicketDO overdue = ticket(1L, CallTicketService.STATUS_HANDLING, 8L, null)
                .setDeadline(new Date(System.currentTimeMillis() - 60_000L));
        when(ticketDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of(overdue));
        try (MockedStatic<TenantManager> tenant = Mockito.mockStatic(TenantManager.class)) {
            tenant.when(() -> TenantManager.withoutTenantCondition(
                            Mockito.<Supplier<List<CallTicketDO>>>any()))
                    .thenAnswer(invocation -> invocation.getArgument(0, Supplier.class).get());
            service.scanOverdue();
        }
        verify(notifyService).send(eq(8L), eq(INotifyService.TYPE_OVERDUE),
                contains("超时未关闭"), any(), eq(1L));
    }

    private CallTicketDO ticket(Long id, int status, Long assignee, Long group) {
        return new CallTicketDO()
                .setId(id)
                .setTicketNo("TK" + id)
                .setTitle("测试工单")
                .setStatus(status)
                .setAssignee(assignee)
                .setAssigneeGroup(group)
                .setDeadline(new Date(System.currentTimeMillis() + 3_600_000L));
    }
}
