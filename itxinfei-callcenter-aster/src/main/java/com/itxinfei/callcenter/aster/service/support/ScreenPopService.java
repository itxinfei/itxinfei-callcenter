package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.pojo.vo.screen.ScreenPopVO;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 来电弹屏取数。
 *
 * <p>数据的唯一来源是 {@code call_info}，不额外维护一份客户档案——号码没接通也会落库，
 * 所以"这个号码打过几次"是真实统计，不是猜的。等以后建了客户表，再把这层接到客户档案上。</p>
 *
 * <p>做弹屏而不是等接通才展示，是因为坐席在振铃那几秒里就需要知道对方是谁。
 * 号码在返回前统一脱敏，全号不出口。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScreenPopService {

    /** 最近通话展示条数 */
    private static final int RECENT_LIMIT = 5;

    private final CallSeatDao callSeatDao;
    private final CallInfoDao callInfoDao;
    private final CallCustomerService callCustomerService;

    /**
     * 按坐席取当前这通电话的弹屏数据。
     *
     * @param seatId 坐席ID
     * @return 坐席存在但当前没有在途通话时，返回座位信息 + 空号码，前端按"空闲"展示
     */
    public ScreenPopVO popup(Long seatId) {
        CallSeatDO seat = callSeatDao.getById(seatId);
        if (seat == null) {
            return null;
        }
        // 归属校验：坐席必须绑定当前登录用户，防同租户水平越权读他人在途通话与客户资料
        Long currentUserId = ShieldUtil.getUserId();
        CallcenterAssert.isTrue(Fc.notNull(currentUserId) && Fc.equalsValue(seat.getUserId(), currentUserId),
                CallcenterError.Auth, "无权查看该坐席的弹屏数据");
        ScreenPopVO vo = new ScreenPopVO();
        vo.setSeatId(seatId);
        vo.setSeatName(seat.getName());
        vo.setExtension(seat.getExtension());
        vo.setRecent(new ArrayList<>());

        CallInfoDO current = findCurrent(seat.getExtension());
        if (current == null || Fc.isBlank(current.getPhone())) {
            return vo;
        }
        String phone = current.getPhone();
        vo.setMaskedPhone(PhoneMasker.mask(phone));
        // 已建档的客户能显示姓名和标签；没档案返回 null，前端提示"陌生号码，可顺手建档"
        vo.setCustomer(callCustomerService.viewByPhone(phone));
        vo.setCallTime(current.getCallTime());
        vo.setCallState(stateLabel(current.getState()));

        long total = callInfoDao.count(Wrappers.getQueryWrapper().eq(CallInfoDO::getPhone, phone));
        long connected = callInfoDao.count(Wrappers.getQueryWrapper()
                .eq(CallInfoDO::getPhone, phone)
                .isNotNull(CallInfoDO::getAnswerTime));
        vo.setTotalCalls((int) total);
        vo.setConnectedCalls((int) connected);
        vo.setConnectRate(total == 0 ? 0D : round(connected * 100D / total));

        List<CallInfoDO> history = callInfoDao.list(Wrappers.getQueryWrapper()
                .eq(CallInfoDO::getPhone, phone)
                .orderBy(CallInfoDO::getCallTime, false)
                .limit(RECENT_LIMIT));
        List<ScreenPopVO.Recent> recent = new ArrayList<>();
        for (CallInfoDO item : history) {
            if (recent.size() >= RECENT_LIMIT) {
                break;
            }
            ScreenPopVO.Recent r = new ScreenPopVO.Recent();
            r.setCallTime(item.getCallTime());
            r.setExtension(item.getExtension());
            r.setState(stateLabel(item.getState()));
            r.setDurationSeconds(durationSeconds(item));
            recent.add(r);
        }
        if (!recent.isEmpty()) {
            vo.setLastCallTime(recent.get(0).getCallTime());
        }
        vo.setRecent(recent);
        return vo;
    }

    /**
     * 取坐席当前在途通话的原始记录，供工单建单复用（建单要真实号码，不能用脱敏值）。
     *
     * @param seatId 坐席ID
     * @return 没有在途通话返回 null
     */
    public CallInfoDO currentCallBySeat(Long seatId) {
        CallSeatDO seat = seatId == null ? null : callSeatDao.getById(seatId);
        if (seat == null) {
            return null;
        }
        // 归属校验：与 popup 同口径，坐席必须绑定当前登录用户。
        // 否则任意同租户登录用户传他人 seatId 就能拿到他人在途通话的真实号码，
        // 再经 /customer/save-from-seat、/ticket/create-from-seat 落库（D-T6-02）。
        Long currentUserId = ShieldUtil.getUserId();
        CallcenterAssert.isTrue(Fc.notNull(currentUserId) && Fc.equalsValue(seat.getUserId(), currentUserId),
                CallcenterError.Auth, "无权查看该坐席的通话");
        return findCurrent(seat.getExtension());
    }

    /**
     * 找该分机当前未挂断的通话。以 {@code hangup_time} 为空为准，
     * 不靠状态字段判断——状态在振铃、接听、保持之间来回变，只有挂断时间是确定的。
     */
    private CallInfoDO findCurrent(String extension) {
        if (Fc.isBlank(extension)) {
            return null;
        }
        List<CallInfoDO> list = callInfoDao.list(Wrappers.getQueryWrapper()
                .eq(CallInfoDO::getExtension, extension)
                .isNull(CallInfoDO::getHangupTime)
                .orderBy(CallInfoDO::getCallTime, false));
        return list.isEmpty() ? null : list.get(0);
    }

    private int durationSeconds(CallInfoDO call) {
        Date answer = call.getAnswerTime();
        Date hangup = call.getHangupTime();
        if (answer == null || hangup == null) {
            return 0;
        }
        long seconds = (hangup.getTime() - answer.getTime()) / 1000L;
        return seconds < 0 ? 0 : (int) seconds;
    }

    private String stateLabel(CallStateEnum state) {
        return state == null ? "" : state.getName();
    }

    private double round(double value) {
        return Math.round(value * 10D) / 10D;
    }
}
