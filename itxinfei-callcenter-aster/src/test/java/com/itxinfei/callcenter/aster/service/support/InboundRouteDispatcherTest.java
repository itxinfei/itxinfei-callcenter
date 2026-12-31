package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueuesDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import org.asteriskjava.fastagi.AgiChannel;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 呼入路由分派的租户边界：目标存在但属于其他租户时必须明确拒绝（CROSS_TENANT），不能静默挂断。
 *
 * <p>起因：生产上 DID/中继属默认租户 000000，技能组建在 000001，分派时 mybatis-flex 租户插件把查询过滤成
 * {@code tenant_code='000000'}，查不到即判 QUEUE_GROUP_NOT_FOUND 挂断。修复后同类引用给出可读原因码。</p>
 */
@ExtendWith(MockitoExtension.class)
class InboundRouteDispatcherTest {

    private static final String CURRENT_TENANT = "000000";
    private static final String OTHER_TENANT = "000001";

    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private CallSkillGroupDao callSkillGroupDao;
    @Mock
    private QueuesDao queuesDao;
    @Mock
    private CallRouteDao ivrRouteDao;
    @Mock
    private PhysicalNameResolver physicalNameResolver;
    @Mock
    private ServiceEvalService serviceEvalService;
    @Mock
    private VoicePathResolver voicePathResolver;

    private InboundRouteDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new InboundRouteDispatcher(callSeatDao, callSkillGroupDao, queuesDao,
                ivrRouteDao, physicalNameResolver, serviceEvalService, voicePathResolver);
        TenantContextHolder.setTenantCode(CURRENT_TENANT);
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    /** 跨租户坐席：按当前租户查不到、跳过租户能查到 → 明确拒绝，且不执行 Dial */
    @Test
    void seatOfOtherTenantIsRejected() {
        CallSeatDO other = new CallSeatDO().setId(1L);
        other.setTenantCode(OTHER_TENANT);
        // scoped 与 anyTenant 走同一 mock：第一次（scoped）null，第二次（anyTenant）返回目标
        when(callSeatDao.getById(1L)).thenReturn(null, other);
        AgiSupport support = mock(AgiSupport.class);

        InboundRouteDispatcher.DispatchResult result = dispatcher.dispatch(support,
                new CallRouteDO().setRouteType(CallRouteTargetEnum.SEAT).setRouteValue("1"));

        assertFalse(result.handled());
        assertEquals("SEAT_CROSS_TENANT", result.reason());
        org.mockito.Mockito.verifyNoInteractions(support);
    }

    /** 跨租户技能组：同样明确拒绝，避免进队列后才失败 */
    @Test
    void skillGroupOfOtherTenantIsRejected() {
        CallSkillGroupDO other = new CallSkillGroupDO().setId(2L);
        other.setTenantCode(OTHER_TENANT);
        AgiSupport support = mock(AgiSupport.class);
        // scoped 与 anyTenant 走同一 mock：第一次（scoped）null，第二次（anyTenant）返回目标
        when(callSkillGroupDao.getById(2L)).thenReturn(null, other);

        InboundRouteDispatcher.DispatchResult result = dispatcher.dispatch(support,
                new CallRouteDO().setRouteType(CallRouteTargetEnum.SKILL_GROUP).setRouteValue("2"));

        assertFalse(result.handled());
        assertEquals("QUEUE_GROUP_CROSS_TENANT", result.reason());
        org.mockito.Mockito.verifyNoInteractions(support);
    }

    /** 跨租户 IVR 路由（按 route_code 引用）：同样明确拒绝 */
    @Test
    void ivrRouteOfOtherTenantIsRejected() {
        when(ivrRouteDao.getOne(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(null,
                ivrRouteOfOtherTenant());

        InboundRouteDispatcher.DispatchResult result = dispatcher.dispatch(mock(AgiSupport.class),
                new CallRouteDO().setRouteType(CallRouteTargetEnum.IVR).setRouteValue("ivr-code-1"));

        assertFalse(result.handled());
        assertEquals("IVR_ROUTE_CROSS_TENANT", result.reason());
    }

    /** 目标彻底不存在：保持原来的 NOT_FOUND 语义，不误报跨租户 */
    @Test
    void missingTargetKeepsNotFoundReason() {
        when(callSkillGroupDao.getById(3L)).thenReturn(null);

        InboundRouteDispatcher.DispatchResult result = dispatcher.dispatch(mock(AgiSupport.class),
                new CallRouteDO().setRouteType(CallRouteTargetEnum.SKILL_GROUP).setRouteValue("3"));

        assertFalse(result.handled());
        assertEquals("QUEUE_GROUP_NOT_FOUND", result.reason());
    }

    private static com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO ivrRouteOfOtherTenant() {
        com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO route =
                new com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO().setId(9L);
        route.setTenantCode(OTHER_TENANT);
        return route;
    }

    /** 同租户坐席：正常分派，且不触发「跳过租户」的确认查询 */
    @Test
    void ownTenantSeatIsDispatchedWithoutExtraLookup() {
        CallSeatDO seat = new CallSeatDO().setId(4L).setExtension("3001").setEnabled(true);
        // 未签入（status 为空或 OFFLINE）的坐席按不在岗处理，直转会被打回；这里给个在线态才走得通拨号
        seat.setTenantCode(CURRENT_TENANT);
        seat.setStatus(SeatStatusEnum.IDLE);
        when(callSeatDao.getById(4L)).thenReturn(seat);
        when(physicalNameResolver.endpointId("3001", CURRENT_TENANT)).thenReturn("t000000_3001");
        AgiSupport support = mock(AgiSupport.class);
        // 接通后要把接听坐席记到通道缓存里：缓存按通道 uniqueId 建键，为空会 NPE，这里补上
        AgiChannel channel = mock(AgiChannel.class);
        lenient().when(channel.getUniqueId()).thenReturn("agi-test-seat-4");
        lenient().when(support.channel()).thenReturn(channel);
        lenient().when(support.exec(anyString(), anyString())).thenReturn(1);
        lenient().when(support.getVariable("DIALSTATUS")).thenReturn("ANSWER");

        InboundRouteDispatcher.DispatchResult result = dispatcher.dispatch(support,
                new CallRouteDO().setRouteType(CallRouteTargetEnum.SEAT).setRouteValue("4"));

        assertTrue(result.handled());
        assertEquals("DIAL_ANSWER", result.reason());
        org.mockito.Mockito.verify(callSeatDao, org.mockito.Mockito.times(1)).getById(4L);
    }
}
