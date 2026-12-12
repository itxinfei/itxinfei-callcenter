package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallDidDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.mapper.RouteMapper;
import com.itxinfei.callcenter.aster.dbs.dao.schedule.CallScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.service.support.ScheduleMatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.platform.exception.CallcenterException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 号码路由：正则完全匹配 + 优先级顺序 + 目标引用校验。
 *
 * <p>match 决定来电被送到哪个坐席/技能组，一旦「前缀匹配」悄悄改成「包含匹配」，
 * 号段相近的客户就会被派错路由；正则非法时跳过而不是整表崩掉也是这里的口径。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallRouteServiceImplTest {

    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private CallScheduleDao callScheduleDao;
    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private CallSkillGroupDao callSkillGroupDao;
    @Mock
    private CallVoiceFileDao callVoiceFileDao;
    @Mock
    private CallTrunkDao callTrunkDao;
    @Mock
    private CallDidDao callDidDao;
    @Mock
    private ScheduleMatcher scheduleMatcher;

    private CallRouteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = Mockito.spy(new CallRouteServiceImpl(callRouteDao, callScheduleDao, callSeatDao,
                callSkillGroupDao, callVoiceFileDao, callTrunkDao, callDidDao, scheduleMatcher));
    }

    // ---------------- match ----------------

    @Test
    void blankNumberMatchesNothing() {
        assertNull(service.match("  ", 1));

        verifyNoInteractions(callRouteDao);
        verifyNoInteractions(scheduleMatcher);
    }

    @Test
    void numberIsTrimmedBeforeMatching() {
        when(callRouteDao.listActive(CallRouteDirectionEnum.INBOUND))
                .thenReturn(List.of(route(1L, "^027123456$", 5)));
        when(scheduleMatcher.isActive(isNull(), any(LocalDateTime.class))).thenReturn(true);

        assertEquals(1L, service.match(" 027123456 ", 1).getId());
    }

    /** matches() 是全串匹配：路由号只是号码的一部分时不能命中，否则相邻号段会串线 */
    @Test
    void regexMustMatchWholeNumber() {
        when(callRouteDao.listActive(CallRouteDirectionEnum.INBOUND))
                .thenReturn(List.of(route(1L, "123456", 5)));

        assertNull(service.match("027123456", 1));
    }

    @Test
    void firstActiveRouteInPriorityOrderWins() {
        when(callRouteDao.listActive(CallRouteDirectionEnum.INBOUND))
                .thenReturn(List.of(route(9L, "^027123456$", 10), route(3L, "^027123456$", 2)));
        when(scheduleMatcher.isActive(isNull(), any(LocalDateTime.class))).thenReturn(true);

        assertEquals(9L, service.match("027123456", 1).getId());
    }

    @Test
    void inactiveScheduleSkipsRoute() {
        when(callRouteDao.listActive(CallRouteDirectionEnum.INBOUND))
                .thenReturn(List.of(routeWithSchedule(1L, "^027123456$", 7L)));
        when(scheduleMatcher.isActive(anyLong(), any(LocalDateTime.class))).thenReturn(false);

        assertNull(service.match("027123456", 1));
    }

    @Test
    void illegalRegexIsSkippedInsteadOfBreakingMatching() {
        when(callRouteDao.listActive(CallRouteDirectionEnum.INBOUND))
                .thenReturn(List.of(route(1L, "([", 10), route(2L, "^027123456$", 1)));
        when(scheduleMatcher.isActive(isNull(), any(LocalDateTime.class))).thenReturn(true);

        assertEquals(2L, service.match("027123456", 1).getId());
    }

    @Test
    void directionDefaultsToInboundWhenNull() {
        when(callRouteDao.listActive(CallRouteDirectionEnum.INBOUND))
                .thenReturn(List.of(route(1L, "^027123456$", 5)));
        when(scheduleMatcher.isActive(isNull(), any(LocalDateTime.class))).thenReturn(true);

        assertEquals(1L, service.match("027123456", null).getId());

        verify(callRouteDao).listActive(CallRouteDirectionEnum.INBOUND);
    }

    // ---------------- create / normalize ----------------

    @Test
    void createFillsDefaultsForDirectionLevelAndTarget() {
        when(callSkillGroupDao.getById(5L)).thenReturn(group(5L, true));
        doReturn(true).when(service).save(any(CallRouteDO.class));

        assertTrue(service.create(routeForm()));

        ArgumentCaptor<CallRouteDO> captor = ArgumentCaptor.forClass(CallRouteDO.class);
        verify(service).save(captor.capture());
        assertEquals(CallRouteDirectionEnum.INBOUND, captor.getValue().getType());
        assertEquals(CallRouteTargetEnum.SKILL_GROUP, captor.getValue().getRouteType());
        assertEquals(0, captor.getValue().getLevel());
        assertEquals(Boolean.TRUE, captor.getValue().getEnabled());
    }

    @Test
    void createRejectsBlankName() {
        CallRouteDO form = routeForm().setName("  ");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("路由名称不能为空", exception.getMessage());
        verify(callRouteDao, never()).existsName(any(), isNull());
    }

    @Test
    void createRejectsDuplicateName() {
        // 目标校验排在重名校验之前，所以先把技能组引用补上，才能走到重名分支
        when(callSkillGroupDao.getById(5L)).thenReturn(group(5L, true));
        when(callRouteDao.existsName("销售组", null)).thenReturn(true);
        CallRouteDO form = routeForm();

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("路由名称已存在", exception.getMessage());
        verify(service, never()).save(any());
    }

    @Test
    void createRejectsIllegalRegex() {
        CallRouteDO form = routeForm().setRouteNum("(");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertTrue(exception.getMessage().contains("路由号码不是合法正则"), exception.getMessage());
    }

    @Test
    void createRejectsLevelOutOfRange() {
        CallRouteDO form = routeForm().setLevel(11);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("优先级需在 0-10 之间", exception.getMessage());
    }

    @Test
    void createRejectsSeatTargetWithoutExtension() {
        when(callSeatDao.getById(8L)).thenReturn(seat(8L, null));
        CallRouteDO form = routeForm()
                .setRouteType(CallRouteTargetEnum.SEAT)
                .setRouteValue("8");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("路由目标坐席还没有绑定分机", exception.getMessage());
    }

    @Test
    void createRejectsOutboundTrunkOnInboundRoute() {
        CallRouteDO form = routeForm()
                .setType(CallRouteDirectionEnum.INBOUND)
                .setRouteType(CallRouteTargetEnum.OUTBOUND)
                .setRouteValue("trunk_9");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("外呼中继只能用于呼出路由", exception.getMessage());
    }

    @Test
    void createRejectsDisabledTrunkTarget() {
        CallTrunkDO trunk = new CallTrunkDO().setId(9L).setName("移动线路").setTrunkType(TrunkTypeEnum.BOTH)
                .setEnabled(Boolean.FALSE);
        when(callTrunkDao.getById(9L)).thenReturn(trunk);
        CallRouteDO form = routeForm()
                .setType(CallRouteDirectionEnum.OUTBOUND)
                .setRouteType(CallRouteTargetEnum.OUTBOUND)
                .setRouteValue("trunk_9");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("中继「移动线路」已停用，不能作为路由目标", exception.getMessage());
    }

    @Test
    void createRejectsInboundOnlyTrunkAsOutboundTarget() {
        CallTrunkDO trunk = new CallTrunkDO().setId(9L).setName("呼入专线").setTrunkType(TrunkTypeEnum.INBOUND)
                .setEnabled(Boolean.TRUE);
        when(callTrunkDao.getById(9L)).thenReturn(trunk);
        CallRouteDO form = routeForm()
                .setType(CallRouteDirectionEnum.OUTBOUND)
                .setRouteType(CallRouteTargetEnum.OUTBOUND)
                .setRouteValue("trunk_9");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("中继「呼入专线」不支持外呼", exception.getMessage());
    }

    @Test
    void createRejectsNonNumericSeatTarget() {
        CallRouteDO form = routeForm()
                .setRouteType(CallRouteTargetEnum.SEAT)
                .setRouteValue("abc");

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.create(form));

        assertEquals("坐席的路由目标值应为数字ID：abc", exception.getMessage());
    }

    /** SIP/IVR 目标暂存自由文本，等对应模块落地再补格式校验 */
    @Test
    void createAcceptsSipFreeTextTarget() {
        doReturn(true).when(service).save(any(CallRouteDO.class));
        CallRouteDO form = routeForm()
                .setRouteType(CallRouteTargetEnum.SIP)
                .setRouteValue("sip:1000@192.168.20.88");

        assertTrue(service.create(form));
    }

    // ---------------- updateRoute ----------------

    @Test
    void updateRouteRequiresId() {
        CallRouteDO form = routeForm();

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.updateRoute(form));

        assertEquals("路由ID不能为空", exception.getMessage());
    }

    /** 日程改回「不限时间」时 updateById 会忽略 null，必须显式清空旧引用 */
    @Test
    void updateRouteClearsScheduleWhenRemoved() {
        CallRouteDO exist = route(1L, "^027123456$", 5);
        exist.setType(CallRouteDirectionEnum.INBOUND);
        exist.setRouteType(CallRouteTargetEnum.SKILL_GROUP);
        exist.setScheduleId(7L);
        doReturn(exist).when(service).getById(1L);
        when(callRouteDao.existsName("销售组", 1L)).thenReturn(false);
        when(callSkillGroupDao.getById(5L)).thenReturn(group(5L, true));
        doReturn(true).when(service).updateById(any(CallRouteDO.class));
        RouteMapper mapper = mock(RouteMapper.class);
        doReturn(mapper).when(service).getMapper();
        CallRouteDO form = new CallRouteDO()
                .setId(1L)
                .setName("销售组")
                .setRouteNum("^027123456$")
                .setRouteValue("5")
                .setLevel(5)
                .setEnabled(Boolean.TRUE);

        assertTrue(service.updateRoute(form));

        verify(mapper).clearSchedule(1L);
    }

    // ---------------- delete ----------------

    @Test
    void deleteRejectsRouteBoundToDid() {
        doReturn(route(1L, "^027123456$", 5)).when(service).getById(1L);
        when(callDidDao.existsByRoute(1L)).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.delete(1L));

        assertEquals("该路由仍绑定 DID，请先调整或删除相关 DID", exception.getMessage());
        verify(service, never()).removeById(anyLong());
    }

    @Test
    void deleteRemovesUnusedRoute() {
        doReturn(route(1L, "^027123456$", 5)).when(service).getById(1L);
        when(callDidDao.existsByRoute(1L)).thenReturn(false);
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

    private static CallRouteDO route(Long id, String routeNum, int level) {
        CallRouteDO route = new CallRouteDO()
                .setId(id)
                .setName("路由" + id)
                .setRouteNum(routeNum)
                .setType(CallRouteDirectionEnum.INBOUND)
                .setRouteType(CallRouteTargetEnum.SKILL_GROUP)
                .setRouteValue("5")
                .setLevel(level)
                .setEnabled(Boolean.TRUE);
        return route;
    }

    private static CallRouteDO routeWithSchedule(Long id, String routeNum, Long scheduleId) {
        CallRouteDO route = route(id, routeNum, 5);
        route.setScheduleId(scheduleId);
        return route;
    }

    private static CallRouteDO routeForm() {
        return new CallRouteDO()
                .setName("销售组")
                .setRouteNum("^027123456$")
                .setRouteValue("5");
    }

    private static CallSkillGroupDO group(Long id, boolean enabled) {
        return new CallSkillGroupDO().setId(id).setName("技能组" + id).setEnabled(enabled);
    }

    private static com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO seat(Long id, String extension) {
        return new com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO()
                .setId(id)
                .setSeatNo("S" + id)
                .setName("坐席" + id)
                .setExtension(extension)
                .setEnabled(Boolean.TRUE);
    }
}
