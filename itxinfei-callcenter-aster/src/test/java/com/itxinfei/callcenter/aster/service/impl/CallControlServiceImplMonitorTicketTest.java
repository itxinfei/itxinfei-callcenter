package com.itxinfei.callcenter.aster.service.impl;

import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AorsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.ContactsDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallMonitorTicketDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallMonitorTicketDO;
import com.itxinfei.callcenter.aster.pojo.dto.MonitorTicketApplyDTO;
import com.itxinfei.callcenter.aster.pojo.vo.call.MonitorTicketVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
import com.itxinfei.callcenter.aster.service.support.ExtensionProvisioner;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.asteriskjava.manager.ManagerConnection;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;

import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 监听票据单测：申请落库、一次一密、时效与四要素匹配。
 *
 * <p>只打票据路径，不拉 AMI。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class CallControlServiceImplMonitorTicketTest {

    /** 内存会话归属校验依赖令牌租户上下文，单测需显式设置，否则 assertOwned 会当成跨租户拒绝 */
    private static final String CURRENT_TENANT = "000000";

    @BeforeEach
    void setUpTenant() {
        TenantContextHolder.setTenantCode(CURRENT_TENANT);
    }

    @AfterEach
    void tearDownTenant() {
        TenantContextHolder.clear();
    }

    @Mock
    private ObjectProvider<ManagerConnection> managerConnectionProvider;
    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private ContactsDao contactsDao;
    @Mock
    private AorsDao aorsDao;
    @Mock
    private ExtensionProvisioner extensionProvisioner;
    @Mock
    private ICallDncService callDncService;
    @Mock
    private CallMonitorTicketDao monitorTicketDao;
    @Mock
    private CallSeatSkillDao callSeatSkillDao;
    @Mock
    private ObjectMapper objectMapper;
    @InjectMocks
    private CallControlServiceImpl service;

    @Test
    void applyPersistsTicket() {
        when(callSeatDao.getById(9L)).thenReturn(seat(9L, 7L));
        seedCall("call-1", 9L);
        MonitorTicketApplyDTO dto = new MonitorTicketApplyDTO();
        dto.setCallId("call-1");
        dto.setMode("barge");
        dto.setSupervisorSeat(9L);
        dto.setOperator(7L);

        MonitorTicketVO vo = service.createMonitorTicket(dto);

        ArgumentCaptor<CallMonitorTicketDO> captor = ArgumentCaptor.forClass(CallMonitorTicketDO.class);
        verify(monitorTicketDao).save(captor.capture());
        CallMonitorTicketDO row = captor.getValue();
        assertEquals("call-1", row.getCallId());
        assertEquals("barge", row.getMode());
        assertEquals(9L, row.getSupervisorSeat());
        assertEquals(7L, row.getHolder());
        assertEquals(Integer.valueOf(0), row.getStatus());
        assertEquals(32, row.getCode().length());
        long remainMs = row.getExpireTime().getTime() - System.currentTimeMillis();
        assertTrue(remainMs > 4 * 60 * 1000L && remainMs <= 5 * 60 * 1000L, "有效期应约 5 分钟");
        assertEquals(vo.getCode(), row.getCode());
    }

    @Test
    void applyRejectsMissingOperator() {
        MonitorTicketApplyDTO dto = new MonitorTicketApplyDTO();
        dto.setCallId("c");
        dto.setSupervisorSeat(9L);
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.createMonitorTicket(dto));
        assertTrue(ex.getMessage().contains("缺少申请人"));
        verify(monitorTicketDao, never()).save(any());
    }

    @Test
    void applyRejectsForeignSeat() {
        // 坐席绑定用户 7，申请人却报 8：不能拿别人的坐席发起监听
        when(callSeatDao.getById(9L)).thenReturn(seat(9L, 7L));
        seedCall("call-1", 9L);
        MonitorTicketApplyDTO dto = new MonitorTicketApplyDTO();
        dto.setCallId("call-1");
        dto.setSupervisorSeat(9L);
        dto.setOperator(8L);
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.createMonitorTicket(dto));
        assertTrue(ex.getMessage().contains("自己绑定的坐席"));
        verify(monitorTicketDao, never()).save(any());
    }

    @Test
    void applyRejectsCrossGroup() {
        // 主管坐席 9 与目标坐席 20 技能组不相交，拒绝监听
        when(callSeatDao.getById(9L)).thenReturn(seat(9L, 7L));
        seedCall("call-1", 20L);
        when(callSeatSkillDao.listBySeat(9L)).thenReturn(List.of(skill(31L)));
        when(callSeatSkillDao.listBySeat(20L)).thenReturn(List.of(skill(32L)));
        MonitorTicketApplyDTO dto = new MonitorTicketApplyDTO();
        dto.setCallId("call-1");
        dto.setSupervisorSeat(9L);
        dto.setOperator(7L);
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.createMonitorTicket(dto));
        assertTrue(ex.getMessage().contains("同一技能组"));
        verify(monitorTicketDao, never()).save(any());
    }

    @Test
    void applyAllowsSameGroup() {
        when(callSeatDao.getById(9L)).thenReturn(seat(9L, 7L));
        seedCall("call-1", 20L);
        when(callSeatSkillDao.listBySeat(9L)).thenReturn(List.of(skill(31L)));
        when(callSeatSkillDao.listBySeat(20L)).thenReturn(List.of(skill(31L), skill(32L)));
        MonitorTicketApplyDTO dto = new MonitorTicketApplyDTO();
        dto.setCallId("call-1");
        dto.setSupervisorSeat(9L);
        dto.setOperator(7L);
        service.createMonitorTicket(dto);
        verify(monitorTicketDao).save(any());
    }

    private CallSeatDO seat(Long id, Long userId) {
        return new CallSeatDO().setId(id).setUserId(userId).setEnabled(Boolean.TRUE);
    }

    private CallSeatSkillDO skill(Long skillId) {
        return new CallSeatSkillDO().setSeatId(1L).setSkillId(skillId);
    }

    /** 把已接通通话塞进服务的内存会话表，走真实的 requireBridged 校验 */
    private void seedCall(String callId, Long seatId) {
        CallControlCallVO call = new CallControlCallVO();
        call.setCallId(callId);
        call.setStatus("ANSWERED");
        call.setAgentChannel("PJSIP/agent-" + seatId);
        call.setTargetChannel("PJSIP/target");
        call.setSeatId(seatId);
        call.setTenantCode(CURRENT_TENANT);
        Map<String, CallControlCallVO> calls = new java.util.concurrent.ConcurrentHashMap<>();
        calls.put(callId, call);
        ReflectionTestUtils.setField(service, "calls", calls);
    }

    @Test
    void applyRejectsUnknownSeat() {
        when(callSeatDao.getById(9L)).thenReturn(null);
        MonitorTicketApplyDTO noSeat = new MonitorTicketApplyDTO();
        noSeat.setCallId("c");
        noSeat.setSupervisorSeat(9L);
        noSeat.setOperator(7L);
        CallcenterException ex1 = assertThrows(CallcenterException.class,
                () -> service.createMonitorTicket(noSeat));
        assertTrue(ex1.getMessage().contains("主管坐席不存在"));
        verify(monitorTicketDao, never()).save(any());
    }

    @Test
    void applyRejectsBadMode() {
        MonitorTicketApplyDTO badMode = new MonitorTicketApplyDTO();
        badMode.setCallId("c");
        badMode.setMode("spy");
        badMode.setSupervisorSeat(9L);
        // 模式是纯参数校验，先于坐席查询，不会走到查库
        assertThrows(CallcenterException.class, () -> service.createMonitorTicket(badMode));
        verify(monitorTicketDao, never()).save(any());
    }

    @Test
    void rejectBlankTicket() {
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "listen", 9L, " "));
        assertTrue(ex.getMessage().contains("缺少监听票据"));
        CallcenterException ex2 = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "listen", 9L, ""));
        assertTrue(ex2.getMessage().contains("缺少监听票据"));
    }

    @Test
    void rejectUnknownTicket() {
        when(monitorTicketDao.getByCode("code-x")).thenReturn(null);
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "listen", 9L, "code-x"));
        assertTrue(ex.getMessage().contains("不存在"));
    }

    @Test
    void rejectUsedTicket() {
        when(monitorTicketDao.getByCode("code-x"))
                .thenReturn(ticket(1L, "c", "listen", 9L, 1, null));
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "listen", 9L, "code-x"));
        assertTrue(ex.getMessage().contains("已使用"));
        verify(monitorTicketDao, never()).consume(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void rejectExpiredTicketAndArchiveIt() {
        when(monitorTicketDao.getByCode("code-x"))
                .thenReturn(ticket(1L, "c", "listen", 9L, 0, new Date(System.currentTimeMillis() - 1000)));
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "listen", 9L, "code-x"));
        assertTrue(ex.getMessage().contains("已过期"));
        verify(monitorTicketDao).markExpired(1L);
    }

    @Test
    void rejectMismatchedRequest() {
        when(monitorTicketDao.getByCode("code-x"))
                .thenReturn(ticket(1L, "other-call", "listen", 9L, 0, null));
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "listen", 9L, "code-x"));
        assertTrue(ex.getMessage().contains("不匹配"));
        verify(monitorTicketDao, never()).consume(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void consumeOnceThenRejectConcurrentReuse() {
        when(monitorTicketDao.getByCode("code-x"))
                .thenReturn(ticket(1L, "c", "whisper", 9L, 0, null));
        when(monitorTicketDao.consume(1L)).thenReturn(true).thenReturn(false);
        // 第一次核销成功
        service.requireUsableTicket("c", "whisper", 9L, "code-x");
        verify(monitorTicketDao).consume(1L);
        // 并发第二次：CAS 失败，拒绝
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.requireUsableTicket("c", "whisper", 9L, "code-x"));
        assertTrue(ex.getMessage().contains("已被使用"));
    }

    private CallMonitorTicketDO ticket(Long id, String callId, String mode, Long seat,
                                       Integer status, Date expireTime) {
        return new CallMonitorTicketDO()
                .setId(id)
                .setCallId(callId)
                .setMode(mode)
                .setSupervisorSeat(seat)
                .setStatus(status)
                .setExpireTime(expireTime == null
                        ? new Date(System.currentTimeMillis() + 5 * 60 * 1000L) : expireTime);
    }
}
