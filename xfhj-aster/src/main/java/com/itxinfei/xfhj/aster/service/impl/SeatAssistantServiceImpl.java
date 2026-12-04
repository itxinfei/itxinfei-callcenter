package com.itxinfei.xfhj.aster.service.impl;

import com.itxinfei.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.xfhj.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.xfhj.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.xfhj.aster.realtime.seat.SeatAssistantBroadcaster;
import com.itxinfei.xfhj.aster.realtime.seat.SeatAssistantEvent;
import com.itxinfei.xfhj.aster.service.ISeatAssistantService;
import com.itxinfei.xfhj.platform.auth.utils.LoginUserContext;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.util.Fc;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 坐席实时助手实现：鉴权 + 事件转发。
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeatAssistantServiceImpl implements ISeatAssistantService {

    private final CallInfoDao callInfoDao;
    private final CallSeatDao callSeatDao;
    private final SeatAssistantBroadcaster broadcaster;

    @Override
    public void checkAccess(String linkedId) {
        JpowerAssert.isTrue(Fc.isNotBlank(linkedId), JpowerError.Business, "缺少通话标识");
        Long userId = LoginUserContext.getUserId();
        JpowerAssert.notNull(userId, JpowerError.Business, "未登录，无法使用坐席助手");
        List<CallSeatDO> mySeats = callSeatDao.listByUserId(userId);
        Set<String> myExtensions = mySeats.stream()
                .map(CallSeatDO::getExtension)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toSet());
        JpowerAssert.isTrue(!myExtensions.isEmpty(), JpowerError.Business,
                "当前用户没有绑定坐席分机，无法使用坐席助手");
        // 转人工后 call_info.extension 记录在途坐席分机；纯机器人阶段无坐席，不允许订阅
        CallInfoDO call = callInfoDao.getByLinkedId(linkedId.trim());
        JpowerAssert.notNull(call, JpowerError.Business, "通话不存在");
        JpowerAssert.isTrue(Fc.isNotBlank(call.getExtension()), JpowerError.Business,
                "通话尚未转人工，暂无坐席助手事件");
        JpowerAssert.isTrue(myExtensions.contains(call.getExtension()), JpowerError.Business,
                "只能查看本人坐席的通话");
    }

    @Override
    public void openStream(String linkedId, HttpServletRequest request, HttpServletResponse response) throws IOException {
        broadcaster.openStream(linkedId.trim(), request, response);
    }

    @Override
    public void publish(SeatAssistantEvent event) {
        broadcaster.publish(event);
    }
}
