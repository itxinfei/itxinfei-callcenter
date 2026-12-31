package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.config.SipClientProperties;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.ContactsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CdrDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.itxinfei.callcenter.aster.service.ICallSkillGroupService;
import com.itxinfei.callcenter.aster.service.support.ExtensionProvisioner;
import com.itxinfei.callcenter.aster.service.support.PhysicalNameResolver;
import com.itxinfei.callcenter.aster.service.support.SeatQueueAvailability;
import org.redisson.api.RedissonClient;
import org.redisson.api.RMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterException;

import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 人工坐席服务：状态机约束与分机开通口径。
 *
 * <p>签入/签出/话后处理是与 Asterisk 队列可用性联动的入口，状态判断一旦放宽，
 * 队列会把电话派给不接单的人；分机开通一旦漏回收，PBX 上会留下无主端点。
 * 这些约束以前没有测试兜底，改动很容易悄悄破坏。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallSeatServiceImplTest {

    private static final String TENANT = "000000";

    @Mock
    private CallSeatDao callSeatDao;
    @Mock
    private CallSeatSkillDao callSeatSkillDao;
    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private ExtensionProvisioner extensionProvisioner;
    @Mock
    private PhysicalNameResolver physicalNameResolver;
    @Mock
    private ICallSkillGroupService callSkillGroupService;
    @Mock
    private CallSkillGroupDao callSkillGroupDao;
    @Mock
    private QueueMembersDao queueMembersDao;
    @Mock
    private ContactsDao contactsDao;
    @Mock
    private CdrDao cdrDao;
    @Mock
    private SipClientProperties sipClientProperties;
    @Mock
    private SeatQueueAvailability seatQueueAvailability;
    @Mock
    private com.itxinfei.callcenter.aster.service.support.SeatStateLogRecorder seatStateLogRecorder;
    @Mock
    private com.itxinfei.callcenter.aster.listener.SeatStatusSyncListener seatStatusSyncListener;
    @Mock
    private RedissonClient redissonClient;
    @Mock
    private EndpointsDao endpointsDao;

    private CallSeatServiceImpl service;

    @BeforeEach
    void setUp() {
        // ONLINE_AGENT 是进程内「坐席→外呼线路」表，签入签出都会读它；mock 默认返回 null 会 NPE。
        // 用 lenient：多数用例不走这条路，严格模式会把这里的桩判成多余桩。
        RMap<Object, Object> onlineAgentMap = Mockito.mock(RMap.class);
        Mockito.lenient().when(redissonClient.getMap(anyString())).thenReturn(onlineAgentMap);
        service = Mockito.spy(new CallSeatServiceImpl(callSeatDao, callSeatSkillDao, callRouteDao,
                extensionProvisioner, physicalNameResolver, callSkillGroupService, callSkillGroupDao,
                queueMembersDao, contactsDao, cdrDao, sipClientProperties, seatQueueAvailability,
                seatStateLogRecorder, seatStatusSyncListener, redissonClient, endpointsDao));
    }

    // ---------------- forceReset（CC-P2-02 卡死坐席的人工出口） ----------------

    @Test
    void forceResetRejectsIllegalTarget() {
        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.forceReset(1L, SeatStatusEnum.BUSY));

        assertTrue(exception.getMessage().contains("不合法"));
        verify(service, never()).getById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    /** 非 BUSY 状态本来就有正常接口可走，强制复位不允许越过程序状态机 */
    @Test
    void forceResetOnlyAcceptsBusySeat() {
        stubSeat(seat(1L, SeatStatusEnum.IDLE));

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.forceReset(1L, SeatStatusEnum.OFFLINE));

        assertTrue(exception.getMessage().contains("不是「通话中」"));
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability, seatStatusSyncListener);
    }

    /** 快照说该分机仍有 Up 通道：这是真实通话，必须拒绝 */
    @Test
    void forceResetRefusesWhenRealChannelStillExists() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.BUSY));
        seat.setEndpointId("3001");
        when(seatStatusSyncListener.endpointTalkingNow("3001")).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.forceReset(1L, SeatStatusEnum.AFTER_CALL));

        assertTrue(exception.getMessage().contains("仍有进行中的通话通道"));
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void forceResetToAfterCallMovesMarkersAndSyncsQueue() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.BUSY));
        seat.setEndpointId("3001");
        when(seatStatusSyncListener.endpointTalkingNow("3001")).thenReturn(false);
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.forceReset(1L, SeatStatusEnum.AFTER_CALL));

        assertEquals(SeatStatusEnum.AFTER_CALL, seat.getStatus());
        verify(seatStatusSyncListener).onForceReset(seat, SeatStatusEnum.AFTER_CALL);
        verify(seatQueueAvailability).sync(seat);
    }

    /** AMI 拿不到快照（对账失败）时不许堵死人工出口——这正是 CC-P2-02 要放掉卡死坐席的场景 */
    @Test
    void forceResetPassesWhenReconciliationUnavailable() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.BUSY));
        seat.setEndpointId("3001");
        when(seatStatusSyncListener.endpointTalkingNow("3001")).thenReturn(false);
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.forceReset(1L, SeatStatusEnum.IDLE));

        assertEquals(SeatStatusEnum.IDLE, seat.getStatus());
        verify(seatStatusSyncListener).onForceReset(seat, SeatStatusEnum.IDLE);
        verify(seatQueueAvailability).sync(seat);
    }

    // ---------------- changeStatus ----------------

    @Test
    void nullStatusIsRejectedBeforeAnyLookup() {
        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.changeStatus(1L, null));

        assertEquals("状态不能为空", exception.getMessage());
        verify(service, never()).getById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void busySeatCannotBeChangedManually() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.BUSY));

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.changeStatus(1L, SeatStatusEnum.REST));

        assertEquals("坐席正在通话中，不能手动改状态，请等通话结束后再操作", exception.getMessage());
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void missingSeatIsRejected() {
        doReturn(null).when(service).getById(1L);

        CallcenterException exception = assertThrows(CallcenterException.class,
                () -> service.changeStatus(1L, SeatStatusEnum.IDLE));

        assertEquals("坐席不存在", exception.getMessage());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void changeStatusWritesNewStatusAndSyncsQueue() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.REST));
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.changeStatus(1L, SeatStatusEnum.IDLE));

        assertEquals(SeatStatusEnum.IDLE, seat.getStatus());
        verify(service).updateById(seat);
        verify(seatQueueAvailability).sync(seat);
    }

    @Test
    void failedUpdateSkipsQueueSync() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.REST));
        doReturn(false).when(service).updateById(seat);

        assertFalse(service.changeStatus(1L, SeatStatusEnum.IDLE));

        verify(service).updateById(seat);
        verify(seatQueueAvailability, never()).sync(any());
    }

    // ---------------- checkIn ----------------

    @Test
    void disabledSeatCannotCheckIn() {
        CallSeatDO seat = seat(1L, SeatStatusEnum.OFFLINE).setEnabled(Boolean.FALSE);
        stubSeat(seat);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.checkIn(1L));

        assertEquals("坐席已停用，不能签入", exception.getMessage());
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void seatWithoutExtensionCannotCheckIn() {
        CallSeatDO seat = seat(1L, SeatStatusEnum.OFFLINE).setExtension(null);
        stubSeat(seat);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.checkIn(1L));

        assertEquals("坐席还没有绑定分机，不能签入", exception.getMessage());
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void nonOfflineSeatCannotCheckInAgain() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.IDLE));

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.checkIn(1L));

        assertEquals("坐席当前状态为「空闲」，无需重复签入", exception.getMessage());
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void offlineSeatChecksInToIdleAndSyncs() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.OFFLINE));
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.checkIn(1L));

        assertEquals(SeatStatusEnum.IDLE, seat.getStatus());
        verify(service).updateById(seat);
        verify(seatQueueAvailability).sync(seat);
    }

    // ---------------- checkOut ----------------

    @Test
    void busySeatCannotCheckOut() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.BUSY));

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.checkOut(1L));

        assertEquals("坐席正在通话中，不能签出，请先结束通话", exception.getMessage());
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void restSeatChecksOutToOfflineAndSyncs() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.REST));
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.checkOut(1L));

        assertEquals(SeatStatusEnum.OFFLINE, seat.getStatus());
        verify(service).updateById(seat);
        verify(seatQueueAvailability).sync(seat);
    }

    /** 离线坐席允许再次签出：签出本身是幂等收尾动作，不应被状态判断挡住 */
    @Test
    void offlineSeatCanStillCheckOut() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.OFFLINE));
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.checkOut(1L));

        assertEquals(SeatStatusEnum.OFFLINE, seat.getStatus());
        verify(seatQueueAvailability).sync(seat);
    }

    // ---------------- resume ----------------

    @Test
    void idleSeatCannotResume() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.IDLE));

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.resume(1L));

        assertEquals("只有小休或话后处理状态可以恢复空闲，当前状态为「空闲」", exception.getMessage());
        verify(service, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
    }

    @Test
    void restSeatResumesToIdle() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.REST));
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.resume(1L));

        assertEquals(SeatStatusEnum.IDLE, seat.getStatus());
        verify(seatQueueAvailability).sync(seat);
    }

    @Test
    void afterCallSeatResumesToIdle() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.AFTER_CALL));
        doReturn(true).when(service).updateById(seat);

        assertTrue(service.resume(1L));

        assertEquals(SeatStatusEnum.IDLE, seat.getStatus());
        verify(seatQueueAvailability).sync(seat);
    }

    // ---------------- create / 分机校验 ----------------

    @Test
    void duplicateSeatNoIsRejected() {
        when(callSeatDao.existsSeatNo("S1001", null, TENANT)).thenReturn(true);
        CallSeatDO form = form();

        CallcenterException exception = inTenant(TENANT,
                () -> assertThrows(CallcenterException.class, () -> service.create(form)));

        assertEquals("工号已存在", exception.getMessage());
        verifyNoInteractions(extensionProvisioner);
    }

    @Test
    void invalidExtensionFormatIsRejected() {
        CallSeatDO form = form().setExtension("30a1");

        CallcenterException exception = inTenant(TENANT,
                () -> assertThrows(CallcenterException.class, () -> service.create(form)));

        assertEquals("分机号只能是 2-16 位数字", exception.getMessage());
        verify(callSeatDao, never()).existsExtension(anyString(), isNull(), eq(TENANT));
        verifyNoInteractions(extensionProvisioner);
    }

    @Test
    void occupiedExtensionIsRejected() {
        when(callSeatDao.existsExtension("3001", null, TENANT)).thenReturn(true);
        CallSeatDO form = form();

        CallcenterException exception = inTenant(TENANT,
                () -> assertThrows(CallcenterException.class, () -> service.create(form)));

        assertEquals("分机号已被本租户其他坐席占用：3001", exception.getMessage());
        verifyNoInteractions(extensionProvisioner);
    }

    @Test
    void createTrimsExtensionAndKeepsPhysicalEndpoint() {
        when(physicalNameResolver.endpointId("3001", TENANT)).thenReturn("phys-3001");
        when(extensionProvisioner.provision("3001", "张三", TENANT)).thenReturn(credential(false));
        doReturn(true).when(service).save(any(CallSeatDO.class));
        CallSeatDO form = form().setExtension(" 3001 ");

        assertTrue(inTenant(TENANT, () -> service.create(form)));

        ArgumentCaptor<CallSeatDO> captor = ArgumentCaptor.forClass(CallSeatDO.class);
        verify(service).save(captor.capture());
        assertEquals("3001", captor.getValue().getExtension());
        assertEquals("phys-3001", captor.getValue().getEndpointId());
        verify(extensionProvisioner).provision("3001", "张三", TENANT);
    }

    @Test
    void createDefaultsToOfflineAndEnabled() {
        doReturn(true).when(service).save(any(CallSeatDO.class));
        CallSeatDO form = form().setStatus(null).setEnabled(null);

        assertTrue(inTenant(TENANT, () -> service.create(form)));

        ArgumentCaptor<CallSeatDO> captor = ArgumentCaptor.forClass(CallSeatDO.class);
        verify(service).save(captor.capture());
        assertEquals(SeatStatusEnum.OFFLINE, captor.getValue().getStatus());
        assertEquals(Boolean.TRUE, captor.getValue().getEnabled());
    }

    @Test
    void maxConcurrentOutOfRangeIsRejected() {
        CallSeatDO form = form().setMaxConcurrent(11);

        CallcenterException exception = inTenant(TENANT,
                () -> assertThrows(CallcenterException.class, () -> service.create(form)));

        assertEquals("最大并发需在 1-10 之间", exception.getMessage());
        verifyNoInteractions(extensionProvisioner);
    }

    /** 业务表没写成功时必须收回刚开通的分机，否则 PBX 上留下无主端点 */
    @Test
    void saveFailureDeprovisionsNewExtension() {
        when(extensionProvisioner.provision("3001", "张三", TENANT)).thenReturn(credential(false));
        doThrow(new IllegalStateException("db down")).when(service).save(any(CallSeatDO.class));
        CallSeatDO form = form();

        assertThrows(IllegalStateException.class, () -> inTenant(TENANT, () -> service.create(form)));

        verify(extensionProvisioner).deprovision("3001", TENANT);
    }

    /** 复用的分机不是本次新建的，落库失败不能顺手回收，否则把别人正在用的分机删了 */
    @Test
    void reusedExtensionIsNotDeprovisionedOnSaveFailure() {
        when(extensionProvisioner.provision("3001", "张三", TENANT)).thenReturn(credential(true));
        doThrow(new IllegalStateException("db down")).when(service).save(any(CallSeatDO.class));
        CallSeatDO form = form();

        assertThrows(IllegalStateException.class, () -> inTenant(TENANT, () -> service.create(form)));

        verify(extensionProvisioner, never()).deprovision(anyString(), anyString());
    }

    // ---------------- updateSeat ----------------

    @Test
    void tenantMigrationIsRejected() {
        CallSeatDO existing = seat(1L, SeatStatusEnum.IDLE);
        existing.setTenantCode("000000");
        stubSeat(existing);
        when(physicalNameResolver.endpointId(anyString(), anyString())).thenReturn("phys-3001");
        // 表单不指定租户，走当前令牌租户（000001）；与库里坐席的 000000 不一致
        CallSeatDO form = new CallSeatDO()
                .setId(1L)
                .setSeatNo("S1")
                .setName("坐席1")
                .setExtension("3001")
                .setEnabled(Boolean.TRUE);

        CallcenterException exception = inTenant("000001",
                () -> assertThrows(CallcenterException.class, () -> service.updateSeat(form)));

        assertEquals("不允许把坐席迁移到其他租户，请新建坐席", exception.getMessage());
        verify(service, never()).updateById(any());
    }

    /** 编辑时留空表示不修改分机：updateById 忽略 null，空表单不能把已有分机清成 NULL */
    @Test
    void blankExtensionKeepsExistingOne() {
        CallSeatDO existing = seat(1L, SeatStatusEnum.IDLE);
        existing.setExtension("3001");
        existing.setEndpointId("phys-3001");
        stubSeat(existing);
        doReturn(true).when(service).updateById(any(CallSeatDO.class));
        CallSeatDO form = seat(1L, SeatStatusEnum.IDLE).setExtension("  ");

        assertTrue(inTenant(TENANT, () -> service.updateSeat(form)));

        ArgumentCaptor<CallSeatDO> captor = ArgumentCaptor.forClass(CallSeatDO.class);
        verify(service).updateById(captor.capture());
        assertEquals("3001", captor.getValue().getExtension());
        assertEquals("phys-3001", captor.getValue().getEndpointId());
        // 分机、姓名、启用状态都没变，不需要重推队列成员
        verify(callSkillGroupService, never()).syncToAsterisk(any());
    }

    // ---------------- bindExtension ----------------

    @Test
    void bindExtensionRejectsEmpty() {
        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.bindExtension(1L, ""));

        assertEquals("分机号不能为空", exception.getMessage());
        verify(service, never()).getById(any());
    }

    /** 空白串过不了长度校验之后会先 trim 再验格式，最终报错落在格式上 */
    @Test
    void bindExtensionTrimsBlankAroundValue() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.IDLE).setExtension("3001"));
        ExtensionCredentialVO credential = credential(false);
        credential.setEndpointId("phys-3002");
        when(extensionProvisioner.provision("3002", "坐席1", TENANT)).thenReturn(credential);
        doReturn(true).when(service).updateById(any(CallSeatDO.class));

        ExtensionCredentialVO result = inTenant(TENANT, () -> service.bindExtension(1L, " 3002 "));

        assertEquals("phys-3002", result.getEndpointId());
        assertEquals("3002", seat.getExtension());
    }

    @Test
    void bindExtensionRejectsInvalidFormat() {
        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.bindExtension(1L, "3o01"));

        assertEquals("分机号只能是 2-16 位数字", exception.getMessage());
        verify(service, never()).getById(any());
    }

    @Test
    void bindExtensionRejectsOccupiedExtension() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.IDLE));
        when(callSeatDao.existsExtension("3002", 1L, TENANT)).thenReturn(true);

        CallcenterException exception = inTenant(TENANT,
                () -> assertThrows(CallcenterException.class, () -> service.bindExtension(1L, "3002")));

        assertEquals("分机号已被本租户其他坐席占用：3002", exception.getMessage());
        assertEquals("3001", seat.getExtension());
        verifyNoInteractions(extensionProvisioner);
    }

    @Test
    void bindExtensionBindsCredentialAndResyncs() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.IDLE).setExtension("3001"));
        ExtensionCredentialVO credential = credential(false);
        credential.setEndpointId("phys-3002");
        when(extensionProvisioner.provision("3002", "坐席1", TENANT)).thenReturn(credential);
        doReturn(true).when(service).updateById(any(CallSeatDO.class));
        CallSeatSkillDO relation = new CallSeatSkillDO();
        relation.setSkillId(5L);
        when(callSeatSkillDao.listBySeat(1L)).thenReturn(List.of(relation));

        ExtensionCredentialVO result = inTenant(TENANT, () -> service.bindExtension(1L, "3002"));

        assertEquals("phys-3002", result.getEndpointId());
        assertEquals("3002", seat.getExtension());
        ArgumentCaptor<CallSeatDO> captor = ArgumentCaptor.forClass(CallSeatDO.class);
        verify(service).updateById(captor.capture());
        assertEquals("phys-3002", captor.getValue().getEndpointId());
        // 换绑要把旧分机回收并重推技能组，否则队列还往老分机派单
        verify(extensionProvisioner).deprovision("3001", TENANT);
        verify(callSkillGroupService).syncToAsterisk(5L);
    }

    // ---------------- delete ----------------

    @Test
    void deleteRejectsSeatStillReferencedByRoute() {
        stubSeat(seat(1L, SeatStatusEnum.OFFLINE));
        when(callRouteDao.existsTarget(CallRouteTargetEnum.SEAT, 1L)).thenReturn(true);

        CallcenterException exception = assertThrows(CallcenterException.class, () -> service.delete(1L));

        assertEquals("坐席仍被路由引用，请先调整路由目标", exception.getMessage());
        verify(service, never()).removeById(any());
    }

    @Test
    void deleteRemovesSeatAndDeprovisionsExtension() {
        CallSeatDO seat = stubSeat(seat(1L, SeatStatusEnum.OFFLINE));
        when(callRouteDao.existsTarget(CallRouteTargetEnum.SEAT, 1L)).thenReturn(false);
        when(callSeatSkillDao.listBySeat(1L)).thenReturn(List.of());
        doReturn(true).when(service).removeById(1L);

        assertTrue(service.delete(1L));

        verify(callSeatSkillDao).removeBySeat(1L);
        verify(extensionProvisioner).deprovision("3001", TENANT);
        verify(callSkillGroupService, never()).syncToAsterisk(any());
    }

    // ---------------- helpers ----------------

    private static CallSeatDO seat(long id, SeatStatusEnum status) {
        CallSeatDO seat = new CallSeatDO()
                .setId(id)
                .setSeatNo("S" + id)
                .setName("坐席" + id)
                .setExtension("300" + (id % 10))
                .setEnabled(Boolean.TRUE)
                .setStatus(status)
                .setMaxConcurrent(1);
        seat.setTenantCode(TENANT);
        return seat;
    }

    private static CallSeatDO form() {
        CallSeatDO seat = new CallSeatDO()
                .setSeatNo("S1001")
                .setName("张三")
                .setExtension("3001");
        return seat;
    }

    private static ExtensionCredentialVO credential(boolean reused) {
        ExtensionCredentialVO credential = new ExtensionCredentialVO();
        credential.setExtension("3001");
        credential.setEndpointId("phys-3001");
        credential.setReused(reused);
        return credential;
    }

    private CallSeatDO stubSeat(CallSeatDO seat) {
        doReturn(seat).when(service).getById(seat.getId());
        return seat;
    }

    /** create/updateSeat/bindExtension 都要读登录令牌的租户上下文 */
    private <T> T inTenant(String tenantCode, Supplier<T> action) {
        TenantContextHolder.setTenantCode(tenantCode);
        try {
            return action.get();
        } finally {
            TenantContextHolder.clear();
        }
    }
}
