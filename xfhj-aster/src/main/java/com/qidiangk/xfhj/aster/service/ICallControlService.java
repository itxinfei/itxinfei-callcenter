package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.pojo.dto.CallControlOriginateDTO;
import com.qidiangk.xfhj.aster.pojo.dto.CallControlTransferDTO;
import com.qidiangk.xfhj.aster.pojo.vo.call.CallControlCallVO;
import com.qidiangk.xfhj.aster.pojo.vo.call.CallControlEventPageVO;

import java.util.List;

/**
 * 呼叫控制服务：点击外呼、挂断、活动通话与 AMI 事件增量。
 *
 * @author 心飞
 */
public interface ICallControlService {

    /**
     * 先振铃坐席终端，坐席接听后拨叫 target 并桥接两路。
     */
    CallControlCallVO originate(CallControlOriginateDTO request);

    /**
     * 挂断呼叫。优先使用服务端记录的坐席/被叫通道，未知 callId 时可用 channel 直接挂断。
     */
    CallControlCallVO hangup(String callId, String channel);

    /**
     * 盲转：把被叫腿重定向到 target，并挂断坐席腿。
     */
    CallControlCallVO transfer(String callId, CallControlTransferDTO request);

    /**
     * 活动通话；includeEnded=true 时返回最近保留的全部会话。
     */
    List<CallControlCallVO> calls(boolean includeEnded);

    /**
     * 按 callId 查询。
     */
    CallControlCallVO call(String callId);

    /**
     * 增量拉取 AMI 事件，afterId 为上一次返回的 lastId。
     */
    CallControlEventPageVO events(long afterId, int limit);

    /**
     * AMI 回调入口，不对业务开放。
     */
    void onOriginateResponse(String actionId, boolean success, String channel, String uniqueId,
                             Integer reason, String detail);

    void onDialBegin(String linkedId, String targetChannel, String targetUniqueId, String dialString);

    void onDialEnd(String linkedId, String targetChannel, String dialStatus);

    void onBridge(String uniqueId1, String uniqueId2, String channel1, String channel2);

    void onHangup(String linkedId, String uniqueId, String channel, Integer cause, String causeTxt);
}
