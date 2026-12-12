package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 坐席状态与 {@code queue_members.paused} 的联动规则。
 *
 * <p>钉住两件事：哪些状态能接队列来电（只有空闲），以及写进 realtime 表的成员接口长什么样。</p>
 */
@ExtendWith(MockitoExtension.class)
class SeatQueueAvailabilityTest {

    @Mock
    private QueueMembersDao queueMembersDao;

    private SeatQueueAvailability availability;

    @BeforeEach
    void setUp() {
        availability = new SeatQueueAvailability(queueMembersDao, new PhysicalNameResolver());
    }

    @Test
    void onlyIdleSeatIsAcceptable() {
        assertTrue(availability.acceptable(SeatStatusEnum.IDLE));

        assertFalse(availability.acceptable(SeatStatusEnum.OFFLINE));
        assertFalse(availability.acceptable(SeatStatusEnum.BUSY));
        assertFalse(availability.acceptable(SeatStatusEnum.REST));
        assertFalse(availability.acceptable(SeatStatusEnum.AFTER_CALL));
        assertFalse(availability.acceptable(null));
    }

    /** 生产路径可达的四种静态状态：只有空闲把 paused 置 0，其余置 1 */
    static Stream<Arguments> pauseMatrix() {
        return Stream.of(
                Arguments.of(SeatStatusEnum.IDLE, false),
                Arguments.of(SeatStatusEnum.REST, true),
                Arguments.of(SeatStatusEnum.OFFLINE, true),
                Arguments.of(SeatStatusEnum.AFTER_CALL, true)
        );
    }

    @ParameterizedTest(name = "{0} → paused={1}")
    @MethodSource("pauseMatrix")
    void seatStatusDrivesPausedFlag(SeatStatusEnum status, boolean paused) {
        CallSeatDO seat = seat("3001", status, "000001");

        availability.sync(seat);

        verify(queueMembersDao).setPausedByInterfaces(paused, List.of("PJSIP/t000001_3001"));
    }

    /**
     * 通话中（BUSY）生产上到不了这里：{@code CallSeatServiceImpl#changeStatus} 禁止手动改成通话中，
     * 状态机置 BUSY 也不调 sync。但万一被误调，这里会把它算成暂停 —— 宁可少派一个客户，
     * 也不能把客户派给正在通话的坐席。这条断言是给后人看的事实说明，不是口径变更。
     */
    @Test
    void busySeatAlsoCountsAsPausedWhenCalledDirectly() {
        CallSeatDO seat = seat("3001", SeatStatusEnum.BUSY, "000001");

        availability.sync(seat);

        verify(queueMembersDao).setPausedByInterfaces(true, List.of("PJSIP/t000001_3001"));
        assertEquals(SeatStatusEnum.BUSY, seat.getStatus());
    }

    @Test
    void seatWithoutExtensionNeverTouchesQueueTable() {
        CallSeatDO noExtension = seat(null, SeatStatusEnum.REST, "000001");
        availability.sync(noExtension);

        CallSeatDO blankExtension = seat("   ", SeatStatusEnum.REST, "000001");
        availability.sync(blankExtension);

        verifyNoInteractions(queueMembersDao);
        assertNull(availability.endpointId(noExtension));
        assertNull(availability.memberInterface(noExtension));
    }

    @Test
    void nullSeatIsIgnored() {
        availability.sync(null);
        verifyNoInteractions(queueMembersDao);
    }

    @Test
    void webSeatEndpointCarriesWebSuffix() {
        CallSeatDO seat = seat("1001", SeatStatusEnum.IDLE, "000000").setSeatType(SeatTypeEnum.WEB);

        assertEquals("1001web", availability.endpointId(seat));
        assertEquals("PJSIP/1001web", availability.memberInterface(seat));
    }

    @Test
    void manualSeatInDefaultTenantKeepsPlainExtension() {
        CallSeatDO seat = seat("1001", SeatStatusEnum.IDLE, "000000").setSeatType(SeatTypeEnum.MANUAL);

        assertEquals("1001", availability.endpointId(seat));
    }

    /** 库里已经写了 endpoint_id 的坐席直接用它，不再按分机号推算，避免两套规则打架 */
    @Test
    void storedEndpointIdWinsOverExtensionRule() {
        CallSeatDO seat = seat("3001", SeatStatusEnum.IDLE, "000001").setEndpointId("t000001_3001");

        assertEquals("t000001_3001", availability.endpointId(seat));
        assertEquals("PJSIP/t000001_3001", availability.memberInterface(seat));
    }

    /** 队列同步失败只能告警：签入/签出是主流程，不能因为改不了 paused 就回滚 */
    @Test
    void daoFailureDoesNotBreakCallerFlow() {
        CallSeatDO seat = seat("3001", SeatStatusEnum.IDLE, "000001");
        when(queueMembersDao.setPausedByInterfaces(false, List.of("PJSIP/t000001_3001")))
                .thenThrow(new IllegalStateException("table locked"));

        assertDoesNotThrow(() -> availability.sync(seat));
    }

    private static CallSeatDO seat(String extension, SeatStatusEnum status, String tenantCode) {
        CallSeatDO seat = new CallSeatDO()
                .setSeatNo("MT0001")
                .setExtension(extension)
                .setSeatType(SeatTypeEnum.MANUAL)
                .setStatus(status);
        // setTenantCode 由父类生成，返回 TenantEntity，不能接在本类的链上
        seat.setTenantCode(tenantCode);
        return seat;
    }
}
