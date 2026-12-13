package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 弹屏取数的坐席归属校验（P1-28 / D-T6-02）。
 *
 * <p>弹屏与「按坐席取在途通话」都必须校验坐席绑定当前登录用户，
 * 否则同租户任意登录用户传他人 seatId 就能拿到他人在途通话的真实号码，
 * 再经 save-from-seat / create-from-seat 落库。</p>
 */
class ScreenPopServiceTest {

    private final CallSeatDao callSeatDao = mock(CallSeatDao.class);
    private final CallInfoDao callInfoDao = mock(CallInfoDao.class);
    private final CallCustomerService callCustomerService = mock(CallCustomerService.class);

    private ScreenPopService service;

    @BeforeEach
    void setUp() {
        service = new ScreenPopService(callSeatDao, callInfoDao, callCustomerService);
    }

    /** 非本人坐席弹屏被拒，错误码口径与线上 401 一致 */
    @Test
    void popupRejectsSeatOwnedBySomeoneElse() {
        when(callSeatDao.getById(1L)).thenReturn(seat(1L, 9L, "1001"));
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::getUserId).thenReturn(7L);
            assertThatThrownBy(() -> service.popup(1L))
                    .isInstanceOf(CallcenterException.class)
                    .hasMessageContaining("无权查看该坐席的弹屏数据");
        }
    }

    /** 按坐席取在途通话同样必须校验归属（D-T6-02 修复点） */
    @Test
    void currentCallBySeatRejectsSeatOwnedBySomeoneElse() {
        when(callSeatDao.getById(1L)).thenReturn(seat(1L, 9L, "1001"));
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::getUserId).thenReturn(7L);
            assertThatThrownBy(() -> service.currentCallBySeat(1L))
                    .isInstanceOf(CallcenterException.class)
                    .hasMessageContaining("无权查看该坐席的通话");
        }
    }

    /** 本人坐席且该分机有在途通话时正常返回原始记录（建单/建档要真实号码） */
    @Test
    void currentCallBySeatReturnsInFlightCallForOwnSeat() {
        when(callSeatDao.getById(1L)).thenReturn(seat(1L, 7L, "1001"));
        CallInfoDO call = new CallInfoDO();
        call.setPhone("13800138001");
        call.setExtension("1001");
        when(callInfoDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of(call));
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::getUserId).thenReturn(7L);
            assertThat(service.currentCallBySeat(1L)).isNotNull();
            assertThat(service.currentCallBySeat(1L).getPhone()).isEqualTo("13800138001");
        }
    }

    /** 座位不存在返回 null，且不触发通话查询 */
    @Test
    void currentCallBySeatReturnsNullWhenSeatMissing() {
        when(callSeatDao.getById(2L)).thenReturn(null);
        assertThat(service.currentCallBySeat(2L)).isNull();
    }

    private static CallSeatDO seat(Long id, Long userId, String extension) {
        CallSeatDO seat = new CallSeatDO();
        seat.setId(id);
        seat.setUserId(userId);
        seat.setExtension(extension);
        return seat;
    }
}
