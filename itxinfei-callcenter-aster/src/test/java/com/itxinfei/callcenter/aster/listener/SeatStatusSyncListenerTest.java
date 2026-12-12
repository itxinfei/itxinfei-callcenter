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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    private SeatStatusSyncListener listener;

    @BeforeEach
    void setUp() {
        listener = new SeatStatusSyncListener(callSeatDao, seatQueueAvailability,
                seatStateLogRecorder, managerConnectionProvider);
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
     * 空快照不得当成“零通道”：否则输出丢失时会把通话中的坐席全刷成话后处理。
     */
    @Test
    void blankSnapshotDoesNotClearBusySeats() throws Exception {
        ManagerConnection connection = connectedConnection("");
        when(managerConnectionProvider.getIfAvailable()).thenReturn(connection);

        ReflectionTestUtils.invokeMethod(listener, "syncByChannels");

        verifyNoInteractions(callSeatDao);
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

    private static CallSeatDO afterCallSeat(Long id) {
        return new CallSeatDO()
                .setId(id)
                .setSeatNo("MT0001")
                .setExtension("3002")
                .setStatus(SeatStatusEnum.AFTER_CALL);
    }
}
