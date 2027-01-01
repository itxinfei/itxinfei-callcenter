package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.dto.CallControlOriginateDTO;
import com.itxinfei.callcenter.aster.pojo.dto.CallControlTransferDTO;
import com.itxinfei.callcenter.aster.pojo.dto.CallControlConsultDTO;
import com.itxinfei.callcenter.aster.pojo.dto.MonitorTicketApplyDTO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlEventPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.call.MonitorTicketVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * 呼叫控制服务：点击外呼、挂断、活动通话与 AMI 事件增量。
 *
 * @author itxinfei（心飞为你飞）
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
     * 咨询转：客户听保持音乐，坐席与被咨询方进入临时会议；完成后再把客户转入。
     */
    CallControlCallVO consult(String callId, CallControlConsultDTO request);

    /**
     * 完成咨询转：客户进入临时会议，坐席退出，客户与被咨询方继续通话。
     */
    CallControlCallVO completeConsult(String callId);

    /**
     * 取消咨询：挂断被咨询方，坐席与客户恢复原来的两方通话。
     */
    CallControlCallVO cancelConsult(String callId);

    /**
     * 三方会议：客户、坐席、第三方进入同一个临时会议。
     */
    CallControlCallVO conference(String callId, CallControlConsultDTO request);

    /**
     * 结束会议：挂断第三方，把坐席与客户恢复成普通两方通话。
     */
    CallControlCallVO endConference(String callId);

    /**
     * 呼叫事件 SSE 流，浏览器用带鉴权的 fetch 长连接订阅。
     * <p>
     * 直接用 Servlet 异步上下文接管响应，绕过 Spring 的 SseEmitter（历史口径：Undertow 时期会把
     * SseEmitter 当成一次性响应，发出 ready 后立刻以 Content-Length 关闭连接；现容器为 Tomcat，做法保留）。
     */
    void stream(HttpServletRequest request, HttpServletResponse response) throws IOException;

    /**
     * 保持：客户腿进等待音乐，坐席腿进静默等待，两条腿同时重定向，避免桥被拆掉时另一端被挂断。
     */
    CallControlCallVO hold(String callId);

    /**
     * 恢复：两条腿同时重定向到等待上下文，再用 AMI Bridge 重建桥接。
     */
    CallControlCallVO unhold(String callId);

    /**
     * 申请监听票据：监听/耳语/强插必须先拿到一次性票据（5 分钟有效），防止接口被拿去无限监听。
     */
    MonitorTicketVO createMonitorTicket(MonitorTicketApplyDTO request);

    /**
     * 监听坐席正在进行的通话。
     *
     * @param mode           listen 只听 / whisper 只对坐席说 / barge 双向强插
     * @param supervisorSeat 主管坐席，先振铃其终端，接听后进入监听
     * @param ticketCode     监听票据码，由 {@link #createMonitorTicket} 下发，一次一密
     */
    CallControlCallVO monitor(String callId, String mode, Long supervisorSeat, String ticketCode);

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

    void onDialEnd(String linkedId, String targetChannel, String dialStatus, String accountCode);

    void onBridge(String uniqueId1, String uniqueId2, String channel1, String channel2);

    /**
     * 第三方真正进入 ConfBridge 后才允许“完成咨询转”，避免还在振铃就把客户丢进空会议。
     */
    void onConfbridgeJoin(String channel, String conference);

    void onHangup(String linkedId, String uniqueId, String channel, Integer cause, String causeTxt);
}
