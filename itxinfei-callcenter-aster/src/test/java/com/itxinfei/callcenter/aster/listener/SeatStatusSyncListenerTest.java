package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.service.support.SeatQueueAvailability;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.asteriskjava.manager.action.CommandAction;
import org.asteriskjava.manager.response.ManagerResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 坐席状态扫描的解析口径与话后处理回收。
 *
 * <p>这里钉的每一条都是实机踩过的坑：State 不在第 4 列、非 PJSIP 通道不能算、
 * 端点名要从通道名里按最后一个 "-" 截断（端点名自带连字符时不能被截断）。写错任何一条，表现都是"状态一次都不变"。</p>
 */
@ExtendWith(MockitoExtension.class)
class SeatStatusSyncListenerTest {

    @Mock
    private CallSeatDao callSeatDao;

    @Mock
    private SeatQueueAvailability seatQueueAvailability;

    @Mock
    private com.itxinfei.callcenter.aster.service.support.SeatStateLogRecorder seatStateLogRecorder;

    @Mock
    private ObjectProvider<ManagerConnection> managerConnectionProvider;

    @Mock
    private LockProvider lockProvider;

    private SeatStatusSyncListener listener;

    @BeforeEach
    void setUp() {
        listener = new SeatStatusSyncListener(callSeatDao, seatQueueAvailability,
                seatStateLogRecorder, managerConnectionProvider, lockProvider);
        // 与 @Value 默认值对齐，避免测试环境未注入时字段为 0（阈值 0 会让兜底立即触发）
        ReflectionTestUtils.setField(listener, "busyTtlSeconds", 900);
        ReflectionTestUtils.setField(listener, "scanFailThreshold", 3);
        ReflectionTestUtils.setField(listener, "failLogInterval", 10);
    }

    @AfterEach
    void tearDown() {
        listener.stopSeatStatusScan();
    }

    @Test
    void picksOnlyUpPjsipEndpointsFromConciseSnapshot() {
        String snapshot = String.join("\n",
                "PJSIP/88888888-00000012!inbound-dialer!s!1!Up!Wait!15",
                "PJSIP/3002-0000000a!outbound-dialer!s!1!Up!Dial!PJSIP/13800138000@88888888",
                "Local/3002@from-internal-0000!from-internal!3002!1!Up!AppDial!(Outgoing)",
                "PJSIP/3001-0000000b!internal!1001!1!Ring!Wait!5",
                "PJSIP/3003-0000000c!internal!1002!1!AGI!agi://192.168.20.1/callout.agi",
                "core show channels concise output ends");

        assertEquals(Set.of("88888888", "3002"), listener.talkingEndpoints(snapshot));
    }

    /** 第 4 列（下标 3）是 Extension/Number，Up 出现在那里也绝不能认成通话中 */
    @Test
    void upInFourthColumnIsNotTreatedAsTalking() {
        String trickLine = "PJSIP/3001-0000000d!internal!1001!Up!Ring!Wait!5";

        assertTrue(listener.talkingEndpoints(trickLine).isEmpty());
    }

    @Test
    void stateComparisonIgnoresCaseAndSurroundingSpaces() {
        String snapshot = "PJSIP/3001-0000000e!internal!1001!1! up !Wait!5";

        assertEquals(Set.of("3001"), listener.talkingEndpoints(snapshot));
    }

    @Test
    void tenantPrefixedEndpointIsKeptWhole() {
        String snapshot = "PJSIP/t000001_3001-0000001a!outbound-dialer!s!1!Up!Dial!PJSIP/13800138000@88888888";

        assertEquals(Set.of("t000001_3001"), listener.talkingEndpoints(snapshot));
    }

    @Test
    void shortOrNamelessLinesAreSkipped() {
        String snapshot = String.join("\n",
                "PJSIP/3001-0000000f",                       // 只有通道名
                "PJSIP/3001-00000010!ctx!s!1",               // 缺 State 列
                "PJSIP/-00000011!ctx!s!1!Up!Wait!5",         // 端点名为空
                "");

        assertTrue(listener.talkingEndpoints(snapshot).isEmpty());
    }

    @Test
    void blankSnapshotYieldsEmptySet() {
        assertTrue(listener.talkingEndpoints(null).isEmpty());
        assertTrue(listener.talkingEndpoints("").isEmpty());
        assertTrue(listener.talkingEndpoints("   \n  ").isEmpty());
    }

    @Test
    void endpointIsCutAtLastDashAfterSlash() {
        assertEquals("1001", listener.endpointOf("PJSIP/1001-00000001"));
        assertEquals("t000001_3001", listener.endpointOf("PJSIP/t000001_3001-00000002"));
        // 端点名自带连字符：按第一个 '-' 截会得到 "sim"，实测导致 DID_TRUNK_MISMATCH
        assertEquals("sim-carrier", listener.endpointOf("PJSIP/sim-carrier-00000005"));
        // Local 通道的 context 自己就带连字符（from-internal），新口径下取到 "88888888@from-internal"；
        // talkingEndpoints 已经把非 PJSIP 通道过滤掉，正常流程走不到这种入参
        assertEquals("88888888@from-internal", listener.endpointOf("Local/88888888@from-internal-00000003"));
    }

    @Test
    void endpointOfRejectsNonChannelStrings() {
        assertNull(listener.endpointOf(null));
        assertNull(listener.endpointOf(""));
        assertNull(listener.endpointOf("PJSIP"));
        assertNull(listener.endpointOf("/-00000004"));
    }

    @Test
    void expiredAfterCallGoesBackToIdleAndReopensQueue() {
        CallSeatDO seat = afterCallSeat(11L);
        when(callSeatDao.getById(11L)).thenReturn(seat);
        setAcwSeconds(30);
        putAfterCallSince(11L, System.currentTimeMillis() - 60_000L);

        listener.releaseAfterCall();

        assertEquals(SeatStatusEnum.IDLE, seat.getStatus());
        verify(callSeatDao).updateById(seat);
        verify(seatQueueAvailability).sync(seat);
        assertTrue(afterCallMarkers().isEmpty(), "回收后要清掉计时标记，否则下一轮会重复更新");
    }

    @Test
    void seatInsideGracePeriodIsLeftAlone() {
        setAcwSeconds(30);
        putAfterCallSince(11L, System.currentTimeMillis());

        listener.releaseAfterCall();

        verifyNoInteractions(callSeatDao);
    }

    @Test
    void zeroAcwDisablesAutoRelease() {
        setAcwSeconds(0);
        putAfterCallSince(11L, System.currentTimeMillis() - 3_600_000L);

        listener.releaseAfterCall();

        verifyNoInteractions(callSeatDao);
    }

    /** 坐席在超时前被别的路径改回了空闲/小休，就不要再按话后处理覆盖它 */
    @Test
    void seatAlreadyLeftAfterCallIsNotOverwritten() {
        CallSeatDO seat = new CallSeatDO().setId(11L).setSeatNo("MT0001").setExtension("3002")
                .setStatus(SeatStatusEnum.REST);
        when(callSeatDao.getById(11L)).thenReturn(seat);
        setAcwSeconds(30);
        putAfterCallSince(11L, System.currentTimeMillis() - 60_000L);

        listener.releaseAfterCall();

        verify(callSeatDao, never()).updateById(any());
        verifyNoInteractions(seatQueueAvailability);
        assertEquals(SeatStatusEnum.REST, seat.getStatus());
    }

    /**
     * 空快照是合法零通道：库里 BUSY 的坐席必须被回收为话后处理。
     * 实测（呼入挂断后）：AMI 无通话时输出为空，若因此跳过对账，MT0003 会永久卡在 BUSY。
     */
    @Test
    void blankSnapshotReleasesBusySeatWithoutChannel() throws Exception {
        ManagerConnection connection = connectedConnection("");
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);
        CallSeatDO seat = busySeat(11L, "3001");
        when(callSeatDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of(seat));

        ReflectionTestUtils.invokeMethod(listener, "syncByChannels");

        assertEquals(SeatStatusEnum.AFTER_CALL, seat.getStatus());
        verify(callSeatDao).updateById(seat);
    }

    /** 快照里确实没有该坐席的通道时，仍要按老口径清成话后处理 */
    @Test
    void snapshotMissingSeatChannelStillClearsToAfterCall() throws Exception {
        ManagerConnection connection = connectedConnection(
                "PJSIP/3002-00000012!inbound-dialer!s!1!Up!Wait!15");
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);
        CallSeatDO seat = busySeat(11L, "3001");
        when(callSeatDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of(seat));

        ReflectionTestUtils.invokeMethod(listener, "syncByChannels");

        assertEquals(SeatStatusEnum.AFTER_CALL, seat.getStatus());
        verify(callSeatDao).updateById(seat);
    }

    /** 强制复位对账：快照里该端点确实有 Up 通道时，必须判定为"仍在通话" */
    @Test
    void endpointTalkingNowMatchesLiveSnapshot() throws Exception {
        ManagerConnection connection = connectedConnection(
                "PJSIP/3001-00000012!inbound-dialer!s!1!Up!Wait!15");
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);

        assertTrue(listener.endpointTalkingNow("3001"));
    }

    /** AMI 空快照 / 未连接都属"对账不可用"，不能误判成还在通话堵死人工出口 */
    @Test
    void endpointTalkingNowIsFalseWithoutUsableSnapshot() throws Exception {
        ManagerConnection blank = connectedConnection("");
        when(managerConnectionProvider.getIfAvailable()).thenReturn(blank);
        assertFalse(listener.endpointTalkingNow("3001"));

        when(managerConnectionProvider.getIfAvailable()).thenReturn(null);
        assertFalse(listener.endpointTalkingNow("3001"));
    }

    private ManagerConnection connectedConnection(String output) throws Exception {
        ManagerConnection connection = mock(ManagerConnection.class);
        when(connection.getState()).thenReturn(ManagerConnectionState.CONNECTED);
        ManagerResponse managerResponse = mock(ManagerResponse.class);
        when(managerResponse.getOutput()).thenReturn(output);
        when(connection.sendAction(any(CommandAction.class), anyLong())).thenReturn(managerResponse);
        return connection;
    }

    private static CallSeatDO busySeat(Long id, String endpointId) {
        return new CallSeatDO()
                .setId(id)
                .setSeatNo("MT0001")
                .setExtension(endpointId)
                .setEndpointId(endpointId)
                .setStatus(SeatStatusEnum.BUSY);
    }

    private void setAcwSeconds(int seconds) {
        ReflectionTestUtils.setField(listener, "acwSeconds", seconds);
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Long> afterCallMarkers() {
        return (Map<Long, Long>) ReflectionTestUtils.getField(listener, "afterCallSince");
    }

    private void putAfterCallSince(long seatId, long since) {
        afterCallMarkers().put(seatId, since);
    }

    /**
     * 快照持续不可用且 BUSY 超过阈值：强制转话后处理，避免坐席永久卡死（CC-P2-02）。
     */
    @Test
    void staleBusyIsForceReleasedWhenSnapshotKeepsFailing() throws Exception {
        // 用命令超时模拟快照不可用（CC-P2-03：AMI 泵被拖住时 sendAction 拿不到响应）；
        // 空快照是合法状态（无通话），不再计入失败轮次
        ManagerConnection connection = mock(ManagerConnection.class);
        when(connection.getState()).thenReturn(ManagerConnectionState.CONNECTED);
        when(connection.sendAction(any(CommandAction.class), anyLong()))
                .thenThrow(new RuntimeException("timeout"));
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);

        CallSeatDO seat = busySeat(11L, "3001");
        when(callSeatDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of(seat));
        setFallback(3, 60, 10);
        putBusySince(11L, System.currentTimeMillis() - 3_600_000L);

        for (int i = 0; i < 3; i++) {
            ReflectionTestUtils.invokeMethod(listener, "syncByChannels");
        }

        assertEquals(SeatStatusEnum.AFTER_CALL, seat.getStatus());
        assertTrue(afterCallMarkers().containsKey(11L), "强制转话后处理后要进入既有回收链，超时自动回空闲");
        assertTrue(busyMarkers().isEmpty(), "清掉 BUSY 计时标记");
        verify(callSeatDao).updateById(seat);
        verify(seatQueueAvailability).sync(seat);
    }

    /**
     * 多实例对账锁：抢到锁才执行整轮扫描，且执行完必须解锁，
     * 否则锁悬挂会让后续每一轮都因抢不到锁而静默跳过。
     */
    @Test
    void scanRoundRunsWholeRoundWhenLockAcquired() {
        SimpleLock simpleLock = mock(SimpleLock.class);
        when(lockProvider.lock(any(LockConfiguration.class))).thenReturn(Optional.of(simpleLock));
        ReflectionTestUtils.setField(listener, "lockingTaskExecutor",
                new DefaultLockingTaskExecutor(lockProvider));

        ReflectionTestUtils.invokeMethod(listener, "scanRound");

        verify(lockProvider).lock(any(LockConfiguration.class));
        verify(simpleLock).unlock();
    }

    /** 没抢到锁就整轮跳过：另一节点正在对账，本轮不得再读同一份快照、写同一批坐席行 */
    @Test
    void scanRoundSkipsEverythingWhenLockMissed() {
        when(lockProvider.lock(any(LockConfiguration.class))).thenReturn(Optional.empty());
        ReflectionTestUtils.setField(listener, "lockingTaskExecutor",
                new DefaultLockingTaskExecutor(lockProvider));

        ReflectionTestUtils.invokeMethod(listener, "scanRound");

        verify(lockProvider).lock(any(LockConfiguration.class));
        verifyNoInteractions(callSeatDao);
    }

    /** 快照失败未到阈值时不动 BUSY 坐席，避免瞬时抖动误放真实通话 */
    @Test
    void busyIsNotTouchedBeforeFailureThreshold() throws Exception {
        ManagerConnection connection = mock(ManagerConnection.class);
        when(connection.getState()).thenReturn(ManagerConnectionState.CONNECTED);
        when(connection.sendAction(any(CommandAction.class), anyLong()))
                .thenThrow(new RuntimeException("timeout"));
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);

        setFallback(3, 60, 10);
        putBusySince(11L, System.currentTimeMillis() - 3_600_000L);

        ReflectionTestUtils.invokeMethod(listener, "syncByChannels");

        verifyNoInteractions(callSeatDao);
    }

    /** 未记录 BUSY 起点的坐席（例如进程刚起、事件还没到）在兜底里跳过，不给乱赋值 */
    @Test
    void busyWithoutStartMarkerIsNotForceReleased() throws Exception {
        ManagerConnection connection = mock(ManagerConnection.class);
        when(connection.getState()).thenReturn(ManagerConnectionState.CONNECTED);
        when(connection.sendAction(any(CommandAction.class), anyLong())).thenReturn(null);
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);

    setFallback(1, 60, 10);

        ReflectionTestUtils.invokeMethod(listener, "syncByChannels");

        // 允许只读列表，但不允许写库改状态
        verify(callSeatDao, never()).updateById(any());
    }

    /**
     * 空快照（无通话时 AMI 实测返回 `Output: \r\n`）是合法状态，不得计入失败轮次去触发兜底：
     * 否则空闲系统会周期性进入“兜底模式”。回收走的是零通道对账，与失败兜底无关。
     */
    @Test
    void blankSnapshotRepeatedlyDoesNotArmFallback() throws Exception {
        ManagerConnection connection = connectedConnection("");
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);

        setFallback(3, 60, 10);
        putBusySince(13L, System.currentTimeMillis() - 3_600_000L);

        for (int i = 0; i < 5; i++) {
            ReflectionTestUtils.invokeMethod(listener, "syncByChannels");
        }

        // 零通道回收不写失败计数，更不能进兜底模式
        assertEquals(0, ((java.util.concurrent.atomic.AtomicInteger)
                ReflectionTestUtils.getField(listener, "scanFailCount")).get());
        assertFalse((Boolean) ReflectionTestUtils.getField(listener, "fallbackNotified"));
    }

private void setFallback(int threshold, int ttlSeconds, int logInterval) {
        ReflectionTestUtils.setField(listener, "scanFailThreshold", threshold);
        ReflectionTestUtils.setField(listener, "busyTtlSeconds", ttlSeconds);
        ReflectionTestUtils.setField(listener, "failLogInterval", logInterval);
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Long> busyMarkers() {
        return (Map<Long, Long>) ReflectionTestUtils.getField(listener, "busySince");
    }

    private void putBusySince(long seatId, long since) {
        busyMarkers().put(seatId, since);
    }

    private static CallSeatDO afterCallSeat(Long id) {
        return new CallSeatDO()
                .setId(id)
                .setSeatNo("MT0001")
                .setExtension("3002")
                .setStatus(SeatStatusEnum.AFTER_CALL);
    }
}
