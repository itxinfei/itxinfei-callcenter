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
     * 保持：客户腿进等待音乐，坐席腿进静默等待，两条腿同时重定向，避免桥被拆掉时另一端被挂断。
     */
    CallControlCallVO hold(String callId);

    /**
     * 恢复：两条腿同时重定向到等待上下文，再用 AMI Bridge 重建桥接。
     */
    CallControlCallVO unhold(String callId);

    /**
     * 监听坐席正在进行的通话。
     *
     * @param mode           listen 只听 / whisper 只对坐席说 / barge 双向强插
     * @param supervisorSeat 主管坐席，先振铃其终端，接听后进入监听
     */
    CallControlCallVO monitor(String callId, String mode, Long supervisorSeat);

    /**
     * 按坐席取当前在通话中的会话。呼入通话没有 Originate 会话，只能从 Asterisk 通道反查；
     * 传入 seatId 时优先查该坐席，为空时返回所有坐席的在途通话。
     */
    List<CallControlCallVO> live(Long seatId);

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
