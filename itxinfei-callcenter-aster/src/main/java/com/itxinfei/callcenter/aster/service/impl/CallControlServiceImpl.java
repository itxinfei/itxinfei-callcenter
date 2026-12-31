package com.itxinfei.callcenter.aster.service.impl;

import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AorsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.ContactsDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AorsDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.ContactsDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallMonitorTicketDao;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallMonitorTicketDO;
import com.itxinfei.callcenter.aster.pojo.dto.CallControlOriginateDTO;
import com.itxinfei.callcenter.aster.pojo.dto.CallControlTransferDTO;
import com.itxinfei.callcenter.aster.pojo.dto.CallControlConsultDTO;
import com.itxinfei.callcenter.aster.pojo.dto.MonitorTicketApplyDTO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlEventPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlEventVO;
import com.itxinfei.callcenter.aster.pojo.vo.call.MonitorTicketVO;
import com.itxinfei.callcenter.aster.service.ICallControlService;
import com.itxinfei.callcenter.aster.service.guard.GuardContext;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;
import com.itxinfei.callcenter.aster.service.guard.OutboundCallGuard;
import com.itxinfei.callcenter.aster.service.support.ExtensionProvisioner;
import com.itxinfei.callcenter.aster.service.support.RecordNoticeResolver;
import com.itxinfei.callcenter.aster.service.support.TenantScope;
import com.itxinfei.callcenter.aster.internal.ari.AriClient;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAriProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.asteriskjava.manager.EventTimeoutException;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.asteriskjava.manager.ResponseEvents;
import org.asteriskjava.manager.action.AbstractManagerAction;
import org.asteriskjava.manager.action.BridgeAction;
import org.asteriskjava.manager.action.CoreShowChannelsAction;
import org.asteriskjava.manager.action.GetVarAction;
import org.asteriskjava.manager.action.HangupAction;
import org.asteriskjava.manager.action.OriginateAction;
import org.asteriskjava.manager.action.RedirectAction;
import org.asteriskjava.manager.action.SetVarAction;
import org.asteriskjava.manager.event.CoreShowChannelEvent;
import org.asteriskjava.manager.event.ResponseEvent;
import org.asteriskjava.manager.response.ManagerResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.WebAsyncUtils;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.util.Fc;

import jakarta.servlet.AsyncContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 呼叫控制实现。
 * <p>
 * 点击外呼走 AMI {@code Originate}：先振铃坐席终端，坐席接听后 Asterisk 进入
 * {@code from-internal} 拨叫被叫，最终由 Asterisk 桥接两路。服务端只保留最近会话与事件，
 * 不写业务库，避免把实时通话状态污染成第二套 CDR。
 *
 * @author itxinfei
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallControlServiceImpl implements ICallControlService {

    private static final String ACTION_ID_PREFIX = "itxinfei-callcenter-ct-";
    /** 会话状态常量：public 供 CallControlRecordRecorder 引用，避免落库组件另立一套状态口径 */
    public static final String STATUS_ORIGINATING = "ORIGINATING";
    public static final String STATUS_RINGING = "RINGING";
    public static final String STATUS_ANSWERED = "ANSWERED";
    public static final String STATUS_HUNGUP = "HUNGUP";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_TRANSFERRED = "TRANSFERRED";
    private static final String STATUS_HOLD = "HOLD";
    private static final String STATUS_CONSULTING = "CONSULTING";
    private static final String STATUS_CONFERENCE = "CONFERENCE";
    /**
     * 保持上下文：客户腿入等待音乐，坐席腿入静默等待，两条腿必须同时重定向，
     * 只重定向一条时 Asterisk 会拆桥并把另一条腿送回拨号计划的下一条 Hangup。
     */
    private static final String HOLD_CUSTOMER_CONTEXT = "hold-moh";
    private static final String HOLD_AGENT_CONTEXT = "hold-agent";
    /**
     * 恢复上下文：两条腿都先进等待，再由 AMI Bridge 重新桥接。
     */
    private static final String RESUME_CONTEXT = "hold-resume";
    /**
     * 监听上下文，坐席接听后按 SPY_MODE 执行 ChanSpy。
     */
    private static final String SPY_CONTEXT = "itxinfei-callcenter-spy";
    /**
     * 动态会议入口：EXTEN 就是房间名，直接进 ConfBridge。
     * 咨询转和三方会议都把现有客户/坐席腿重定向到这里，第三方用 Originate 拨入同一房间。
     */
    private static final String CONF_ENTER_CONTEXT = "itxinfei-callcenter-conf-enter";
    private static final String THIRD_ACTION_PREFIX = "itxinfei-callcenter-third-";
    /** 监听腿 Originate 的 actionId 前缀：OriginateResponse 据此把通道回填到 call.spyChannel */
    private static final String SPY_ACTION_PREFIX = "itxinfei-callcenter-spy-";
    private static final String THIRD_CALLER_PREFIX = "咨询方";
    private static final String SPY_MODE_LISTEN = "bq";
    private static final String SPY_MODE_WHISPER = "bwq";
    private static final String SPY_MODE_BARGE = "bBq";
    private static final int MAX_EVENTS = 500;
    /** 监听票据有效时长：5 分钟，足够主管走到话机前接听 */
    private static final long MONITOR_TICKET_TTL_MS = 5 * 60 * 1000L;
    private static final int MAX_RETAINED_CALLS = 500;
    /** 呼入通话没有 Originate 会话，靠通道快照补建的"影子会话"用这个前缀，便于与真实会话区分 */
    private static final String LIVE_CALL_ID_PREFIX = "live-";

    private final ObjectProvider<ManagerConnection> managerConnectionProvider;
    private final CallSeatDao callSeatDao;
    private final ContactsDao contactsDao;
    private final AorsDao aorsDao;
    private final ExtensionProvisioner extensionProvisioner;
    private final OutboundCallGuard outboundCallGuard;
    private final RecordNoticeResolver recordNoticeResolver;
    private final CallMonitorTicketDao monitorTicketDao;
    private final CallSeatSkillDao callSeatSkillDao;
    private final ObjectMapper objectMapper;
    private final AsteriskAriProperties ariProperties;
    private final AriClient ariClient;
    /** 点击外呼链路的通话记录落库，见 {@link com.itxinfei.callcenter.aster.service.support.CallControlRecordRecorder} */
    private final com.itxinfei.callcenter.aster.service.support.CallControlRecordRecorder recordRecorder;

    /**
     * 录音回传地址（Asterisk dialplan 里 curl 的目标，需带协议与端口）。
     * 留空 = Asterisk 只把录音落本地 monitor 目录，不上传对象存储。
     */
    @Value("${asterisk.record.url:}")
    private String recordUrl;

    /**
     * callId -> 会话。会话字段在 AMI 线程与 HTTP 线程之间更新，统一用对象锁保护。
     */
    private final Map<String, CallControlCallVO> calls = new ConcurrentHashMap<>();

    /**
     * uniqueId / linkedId / channel 反查 callId，AMI 事件的通道标识并不总是带 ActionId。
     */
    private final Map<String, String> callIdByChannelKey = new ConcurrentHashMap<>();

    private final AtomicLong eventSequence = new AtomicLong();
    private final Deque<CallControlEventVO> events = new ArrayDeque<>();
    private final List<SseClient> sseClients = new CopyOnWriteArrayList<>();
    /**
     * 正在收尾的第三方 Local 通道基名。Local 通道挂断会来 ;1/;2 两条事件，
     * 第二条不能在会话字段被清理后再把整通电话标成挂断。
     */
    /** 正在主动回收第三方的 callId -> 记录时间；Local 两半和它拉起的 PJSIP 腿都要抑制 */
    private final java.util.Map<String, Long> closingThirdCalls = new ConcurrentHashMap<>();
    private static final long THIRD_CLOSING_TTL_MS = 15_000L;

    @Override
    public CallControlCallVO originate(CallControlOriginateDTO request) {
        cleanupSessions();
        CallSeatDO seat = callSeatDao.getById(request.getSeatId());
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        CallcenterAssert.notEmpty(seat.getExtension(), CallcenterError.Business, "坐席还没有绑定分机");

        String device = Fc.isBlank(request.getDevice()) ? "auto" : request.getDevice().trim().toLowerCase();
        String endpoint = resolveAgentEndpoint(seat, device);
        String target = request.getTarget().trim();
        // 发起前守卫（M3）：禁呼名单三层判定 + 禁呼时段 + 建连限流，命中直接拒绝，避免占线路和封号风险；
        // 拦截原因会写入 call_intercept_log（号码掩码）
        GuardDecision guardDecision = outboundCallGuard.check(GuardContext.builder()
                .scene(GuardContext.SCENE_MANUAL)
                .tenantCode(seat.getTenantCode())
                .phone(target)
                .operator(seat.getId())
                .build());
        CallcenterAssert.isTrue(guardDecision.isAllowed(), CallcenterError.Business,
                Fc.isBlank(guardDecision.getReason()) ? "被叫号码被外呼守卫拦截" : guardDecision.getReason());
        String callerId = Fc.isBlank(request.getCallerId()) ? seat.getExtension() : request.getCallerId().trim();
        int timeout = request.getTimeout() == null ? 30 : request.getTimeout();

        String callId = UUID.randomUUID().toString().replace("-", "");
        String actionId = ACTION_ID_PREFIX + callId;

        CallControlCallVO call = new CallControlCallVO();
        call.setCallId(callId);
        call.setSeatId(seat.getId());
        call.setSeatNo(seat.getSeatNo());
        call.setSeatName(seat.getName());
        call.setExtension(seat.getExtension());
        call.setAgentEndpoint(endpoint);
        call.setDevice("web".equals(device) ? "web"
                : "udp".equals(device) ? "udp"
                : endpoint.endsWith("web") ? "web" : "udp");
        call.setTarget(target);
        call.setTenantCode(seat.getTenantCode());
        // 录音标识：Asterisk MixMonitor 以此命名录音文件并在通话结束后回传，落库时写进 call_info.file_id
        String recordId = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        call.setFileId(recordId);
        call.setStatus(STATUS_ORIGINATING);
        call.setDetail("Originate 已下发");
        call.setCreatedAt(now());
        calls.put(callId, call);
        emit(call, "ORIGINATE_SENT", "坐席端点=" + endpoint + ", 被叫=" + target);

        OriginateAction action = new OriginateAction();
        action.setActionId(actionId);
        action.setChannel("PJSIP/" + endpoint);
        action.setContext("from-internal");
        action.setExten(target);
        action.setPriority(1);
        action.setCallerId(callerId);
        action.setTimeout((long) timeout * 1000L);
        action.setAsync(Boolean.TRUE);
        action.setAccount(actionId);
        // 通道变量：dialplan 用 RECORD_ID 命名录音，用 ITXINFEI_CALLCENTER_RECORD_URL 决定回传目标（空则只落本地）
        action.setVariable("RECORD_ID", recordId);
        action.setVariable("ITXINFEI_CALLCENTER_RECORD_URL", recordUrl == null ? "" : recordUrl);
        // 合规告知音：值为 Asterisk 本地落地路径；租户关闭或未指定音频文件时为空串，dialplan 直接跳过
        action.setVariable("NOTICE_FILE", recordNoticeResolver.resolveNoticeFile(seat.getTenantCode()));

        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            fail(call, "AMI 连接未就绪");
            CallcenterAssert.isTrue(false, CallcenterError.Business, "AMI 连接未就绪");
        }
        try {
            ManagerResponse response = connection.sendAction(action, 5000L);
            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                fail(call, "Originate 被 Asterisk 拒绝: " + (response == null ? "空响应" : response.getMessage()));
                CallcenterAssert.isTrue(false, CallcenterError.Business,
                        "Originate 被 Asterisk 拒绝: " + (response == null ? "空响应" : response.getMessage()));
            }
            // OriginateAction 是 EventGeneratingAction，响应本身带 UniqueId；不能只等 AMI 事件，
            // 部分连接实现会把响应事件消费掉，不再次分发给 @AmiListener。
            String channel = response.getAttribute("Channel");
            String uniqueId = response.getUniqueId();
            if (Fc.isBlank(channel) || Fc.isBlank(uniqueId)) {
                String[] fromChannels = findChannelByActionId(actionId);
                if (Fc.isBlank(channel)) {
                    channel = fromChannels[0];
                }
                if (Fc.isBlank(uniqueId)) {
                    uniqueId = fromChannels[1];
                }
            }
            onOriginateResponse(actionId, true, channel, uniqueId, 0, "sendAction response");
            log.info("[CallControl] Originate 已下发, call={}, seat={}, endpoint={}, target={}, channel={}, uniqueId={}",
                    callId, seat.getId(), endpoint, target, channel, uniqueId);
            return copy(call);
        } catch (Exception exception) {
            if (!STATUS_FAILED.equals(call.getStatus())) {
                fail(call, "Originate 下发失败: " + exception.getMessage());
            }
            throw exception instanceof RuntimeException runtime
                    ? runtime : new IllegalStateException("Originate 下发失败", exception);
        }
    }

    @Override
    public CallControlCallVO hangup(String callId, String channel) {
        CallControlCallVO call = calls.get(callId);
        if (call != null) {
            assertOwned(call);
        }
        if (call == null) {
            CallcenterAssert.notEmpty(channel, CallcenterError.Business, "通话不存在且未提供 channel");
            ManagerResponse response = sendHangup(channel);
            CallcenterAssert.isTrue(response != null && "Success".equalsIgnoreCase(response.getResponse()),
                    CallcenterError.Business, "挂断失败: " + (response == null ? "空响应" : response.getMessage()));
            CallControlCallVO orphan = new CallControlCallVO();
            orphan.setCallId(callId);
            orphan.setAgentChannel(channel);
            orphan.setStatus(STATUS_HUNGUP);
            orphan.setDetail("按 channel 挂断");
            orphan.setCreatedAt(now());
            orphan.setEndedAt(now());
            emit(orphan, "HUNGUP", "按 channel 挂断: " + channel);
            return orphan;
        }

        synchronized (call) {
            // TRANSFERRED 是“坐席已退出、客户与第三方还在会议”的终态；
            // 仍允许按 callId 结束残留会议，否则这通电话只能等对方自己挂。
            if (isTerminal(call.getStatus()) && !STATUS_TRANSFERRED.equals(call.getStatus())) {
                return copy(call);
            }
            List<String> channels = new ArrayList<>();
            if (Fc.isNotBlank(channel)) {
                channels.add(channel);
            } else if (STATUS_TRANSFERRED.equals(call.getStatus())) {
                if (Fc.isNotBlank(call.getTargetChannel())) {
                    channels.add(call.getTargetChannel());
                }
                if (Fc.isNotBlank(call.getThirdChannel()) && !channels.contains(call.getThirdChannel())) {
                    channels.add(call.getThirdChannel());
                }
                // 转接后新目标腿不在 target/third 里，漏挂就是长期残留
                if (Fc.isNotBlank(call.getTransferredChannel())
                        && !channels.contains(call.getTransferredChannel())) {
                    channels.add(call.getTransferredChannel());
                }
            } else {
                if (Fc.isNotBlank(call.getAgentChannel())) {
                    channels.add(call.getAgentChannel());
                }
                if (Fc.isNotBlank(call.getTargetChannel()) && !channels.contains(call.getTargetChannel())) {
                    channels.add(call.getTargetChannel());
                }
            }
            CallcenterAssert.isTrue(!channels.isEmpty(), CallcenterError.Business, "通话还没有通道，无法挂断");

            for (String item : channels) {
                try {
                    ManagerResponse response = sendHangup(item);
                    if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                        log.warn("[CallControl] 挂断通道失败, call={}, channel={}, response={}",
                                callId, item, response == null ? "空响应" : response.getMessage());
                    }
                } catch (RuntimeException exception) {
                    // 单通道请求异常不影响其余通道继续挂断，但真实原因必须进日志
                    log.warn("[CallControl] 挂断通道 AMI 请求异常, call={}, channel={}: {}",
                            callId, item, exception.getMessage());
                }
            }
            // 监听腿不属于 agent/target，挂断时必须单独回收，否则 ChanSpy 通道一直占线
            closeMonitorLeg(call);
            call.setStatus(STATUS_HUNGUP);
            // 座席在工作台点的挂断，挂断方口径与 call_info 历史数据一致
            call.setClosedBy("agent");
            call.setDetail("API 挂断");
            call.setEndedAt(now());
            emit(call, "HUNGUP", "API 挂断: " + String.join(",", channels));
            return copy(call);
        }
    }

    @Override
    public CallControlCallVO transfer(String callId, CallControlTransferDTO request) {
        CallControlCallVO call = calls.get(callId);
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话不存在: " + callId);

        String target = request.getTarget();
        // 与其他动作一致持 call 锁：AMI 事件线程可能并发改状态，不加锁会丢更新
        synchronized (call) {
            CallcenterAssert.isTrue(!isTerminal(call.getStatus()), CallcenterError.Business, "通话已结束，无法转接");
            CallcenterAssert.isTrue("ANSWERED".equals(call.getStatus()), CallcenterError.Business, "只有已接通的通话才能转接");
            CallcenterAssert.isTrue(Fc.isNotBlank(call.getTargetChannel()), CallcenterError.Business, "被叫通道为空，无法转接");

            // 被叫腿进 from-internal 前必须先有 TENANT_ID：dialplan 的内部呼叫/会议扩展靠它决定端点命名空间，
            // 拿不到就直接 Goto(reject) 把客户挂断（外线中继腿本来就没有这个变量，实测盲转成"客户被挂"）
            setChannelVariable(call.getTargetChannel(), "TENANT_ID", tenantForCall(call));
            ManagerResponse response = sendRedirect(call.getTargetChannel(), target);
            CallcenterAssert.isTrue(response != null && "Success".equalsIgnoreCase(response.getResponse()),
                    CallcenterError.Business, "转接被 Asterisk 拒绝: " + (response == null ? "空响应" : response.getMessage()));

            // 被叫腿已经重定向到新目标，坐席腿留在桥里没有意义，主动挂断。
            if (Fc.isNotBlank(call.getAgentChannel())) {
                try {
                    ManagerResponse hangup = sendHangup(call.getAgentChannel());
                    if (hangup == null || !"Success".equalsIgnoreCase(hangup.getResponse())) {
                        log.warn("[CallControl] 转接后挂断坐席失败, call={}, channel={}, response={}",
                                callId, call.getAgentChannel(), hangup == null ? "空响应" : hangup.getMessage());
                    }
                } catch (RuntimeException exception) {
                    log.warn("[CallControl] 转接后挂断坐席 AMI 请求异常, call={}, channel={}: {}",
                            callId, call.getAgentChannel(), exception.getMessage());
                }
            }
            call.setStatus(STATUS_TRANSFERRED);
            call.setClosedBy("agent");
            call.setDetail("盲转至 " + target);
            call.setEndedAt(now());
            emit(call, "TRANSFERRED", "盲转: " + call.getTargetChannel() + " -> " + target + "@from-internal");
            log.info("[CallControl] 盲转完成, call={}, transferee={}, target={}, agent={}",
                    callId, call.getTargetChannel(), target, call.getAgentChannel());
            return copy(call);
        }
    }

    @Override
    public CallControlCallVO consult(String callId, CallControlConsultDTO request) {
        CallControlCallVO call = requireTwoParty(callId, "咨询转");
        String target = request.getTarget().trim();
        String room = newConferenceRoom();
        synchronized (call) {
            CallcenterAssert.isTrue(!Boolean.TRUE.equals(call.getHeld()), CallcenterError.Business,
                    "通话保持中，先恢复再进行咨询转");
            redirectConsultingLegs(call, room);
            try {
                ThirdLeg third = originateThird(call, target, room);
                call.setThirdTarget(target);
                call.setThirdChannel(third.channel());
                call.setThirdJoined(Boolean.FALSE);
                call.setThirdAnswerNotified(Boolean.FALSE);
                call.setRoom(room);
                // 会议录音以 conf_<room> 为 recordId，先占位，回传后由 saveFile 换成真实文件 ID
                recordRecorder.bindFileId(callId, "conf_" + room, call.getTenantCode());
                call.setStatus(STATUS_CONSULTING);
                call.setDetail("正在咨询 " + target + "，客户听保持音乐");
                emit(call, "CONSULT", "咨询方=" + target + ", 房间=" + room + ", 通道=" + third.channel());
                log.info("[CallControl] 咨询转已发起, call={}, target={}, room={}, third={}",
                        callId, target, room, third.channel());
                return copy(call);
            } catch (RuntimeException exception) {
                recoverTwoParty(call, "咨询方呼叫失败，已恢复双方通话");
                throw exception;
            }
        }
    }

    @Override
    public CallControlCallVO completeConsult(String callId) {
        CallControlCallVO call = requireStatus(callId, STATUS_CONSULTING, "完成咨询转");
        synchronized (call) {
            CallcenterAssert.notEmpty(call.getThirdChannel(), CallcenterError.Business, "被咨询方还没有接通，不能完成转接");
            CallcenterAssert.isTrue(Boolean.TRUE.equals(call.getThirdJoined()), CallcenterError.Business,
                    "被咨询方还没有进入会议，不能完成转接");
            CallcenterAssert.notEmpty(call.getRoom(), CallcenterError.Business, "咨询会议房间为空");
            requireSuccess(new RedirectAction(call.getTargetChannel(), CONF_ENTER_CONTEXT,
                    call.getRoom(), 1), "把客户转入咨询会议");

            // 先把状态改成终态，避免坐席腿挂断事件把这通电话标成整通结束。
            String target = call.getThirdTarget();
            call.setStatus(STATUS_TRANSFERRED);
            call.setClosedBy("agent");
            call.setDetail("咨询转完成，客户与 " + target + " 继续通话");
            emit(call, "TRANSFERRED", "咨询转完成: 客户 -> " + target + ", 房间=" + call.getRoom());
            if (Fc.isNotBlank(call.getAgentChannel())) {
                sendHangupQuietly(call.getAgentChannel());
            }
            log.info("[CallControl] 咨询转完成, call={}, customer={}, target={}, room={}",
                    callId, call.getTargetChannel(), target, call.getRoom());
            return copy(call);
        }
    }

    @Override
    public CallControlCallVO cancelConsult(String callId) {
        CallControlCallVO call = requireStatus(callId, STATUS_CONSULTING, "取消咨询");
        synchronized (call) {
            rememberThirdClosing(call);
            sendHangupQuietly(call.getThirdChannel());
            restoreTwoParty(call, "已取消咨询，恢复双方通话");
            return copy(call);
        }
    }

    @Override
    public CallControlCallVO conference(String callId, CallControlConsultDTO request) {
        CallControlCallVO call = requireTwoParty(callId, "三方会议");
        String target = request.getTarget().trim();
        String room = newConferenceRoom();
        synchronized (call) {
            CallcenterAssert.isTrue(!Boolean.TRUE.equals(call.getHeld()), CallcenterError.Business,
                    "通话保持中，先恢复再拉三方会议");
            redirectBothToConference(call, room);
            try {
                ThirdLeg third = originateThird(call, target, room);
                call.setThirdTarget(target);
                call.setThirdChannel(third.channel());
                call.setThirdJoined(Boolean.FALSE);
                call.setThirdAnswerNotified(Boolean.FALSE);
                call.setRoom(room);
                // 会议录音以 conf_<room> 为 recordId，先占位，回传后由 saveFile 换成真实文件 ID
                recordRecorder.bindFileId(callId, "conf_" + room, call.getTenantCode());
                call.setStatus(STATUS_CONFERENCE);
                call.setDetail("三方会议，正在呼叫 " + target);
                emit(call, "CONFERENCE", "第三方=" + target + ", 房间=" + room + ", 通道=" + third.channel());
                log.info("[CallControl] 三方会议已发起, call={}, target={}, room={}, third={}",
                        callId, target, room, third.channel());
                return copy(call);
            } catch (RuntimeException exception) {
                recoverTwoParty(call, "第三方呼叫失败，已恢复双方通话");
                throw exception;
            }
        }
    }

    @Override
    public CallControlCallVO endConference(String callId) {
        CallControlCallVO call = requireStatus(callId, STATUS_CONFERENCE, "结束会议");
        synchronized (call) {
            rememberThirdClosing(call);
            sendHangupQuietly(call.getThirdChannel());
            restoreTwoParty(call, "会议已结束，恢复双方通话");
            return copy(call);
        }
    }

    @Override
    public void stream(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache");
        // 中间代理（Nginx/网关）默认会缓冲 text/event-stream，关闭缓冲才能逐条下发
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Connection", "keep-alive");

        AsyncContext asyncContext;
        DeferredResult<Void> deferred = new DeferredResult<>(null);
        try {
            // 必须让 Spring 的 WebAsyncManager 接管，否则 DispatcherServlet 认为请求已处理完，
            // 会在控制器返回后立刻按 Content-Length 结束响应，SSE 只能发出 ready。
            WebAsyncUtils.getAsyncManager(request).startDeferredResultProcessing(deferred);
            asyncContext = request.getAsyncContext();
        } catch (Exception exception) {
            throw new IOException("SSE 异步上下文启动失败", exception);
        }
        // 0 表示不超时，由客户端断开或心跳失败触发收尾
        asyncContext.setTimeout(0);
        log.debug("[CallControl] SSE 已建立 asyncStarted={}, timeout={}", request.isAsyncStarted(), asyncContext.getTimeout());
        PrintWriter writer = response.getWriter();
        // SSE 建连后请求线程即结束，租户上下文不再可用，必须把令牌租户记在连接上供广播过滤
        SseClient client = new SseClient(asyncContext, deferred, writer, TenantScope.current());
        sseClients.add(client);
        try {
            client.send("ready", null, objectMapper.writeValueAsString(Map.of(
                    "lastId", eventSequence.get(),
                    "timestamp", now()
            )));
        } catch (Exception exception) {
            log.warn("[CallControl] SSE 建立失败: {}", exception.getMessage());
            client.close();
        }
    }

    /**
     * 心跳只发注释行，不占用事件 ID；20 秒一次避免中间代理把空闲长连接掐掉。
     */
    @Scheduled(fixedDelay = 20000L)
    @SchedulerLock(name = "CallControlServiceImpl#streamHeartbeat")
    public void streamHeartbeat() {
        log.debug("[CallControl] SSE 心跳 clients={}", sseClients.size());
        for (SseClient client : sseClients) {
            client.comment("ping");
        }
    }

    /**
     * 一个 SSE 客户端。直接持有 Servlet 异步上下文，不依赖 Spring 的 SseEmitter，
     * 避免容器把响应当成同步请求在 ready 之后立刻以 Content-Length 结束。
     */
    private final class SseClient {
        private final AsyncContext asyncContext;
        private final DeferredResult<Void> deferred;
        private final PrintWriter writer;
        /** 建连时的令牌租户，用于事件广播隔离 */
        private final String tenantCode;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private SseClient(AsyncContext asyncContext, DeferredResult<Void> deferred, PrintWriter writer, String tenantCode) {
            this.asyncContext = asyncContext;
            this.deferred = deferred;
            this.writer = writer;
            this.tenantCode = tenantCode;
        }

        private boolean send(String eventName, Long eventId, String data) {
            synchronized (this) {
                if (closed.get()) {
                    return false;
                }
                try {
                    if (eventId != null) {
                        writer.write("id:" + eventId + "\n");
                    }
                    if (eventName != null) {
                        writer.write("event:" + eventName + "\n");
                    }
                    for (String line : data.split("\n", -1)) {
                        writer.write("data:" + line + "\n");
                    }
                    writer.write("\n");
                    writer.flush();
                    return true;
                } catch (Exception exception) {
                    log.debug("[CallControl] SSE 客户端已断开: {}", exception.getMessage());
                    close();
                    return false;
                }
            }
        }

        private void comment(String comment) {
            synchronized (this) {
                if (closed.get()) {
                    return;
                }
                try {
                    writer.write(":" + comment + "\n\n");
                    writer.flush();
                } catch (Exception exception) {
                    log.debug("[CallControl] SSE 心跳失败，关闭连接: {}", exception.getMessage());
                    close();
                }
            }
        }

        private void close() {
            if (closed.compareAndSet(false, true)) {
                sseClients.remove(this);
                log.debug("[CallControl] SSE 连接关闭");
                try {
                    // 交给 Spring 的 DeferredResult 收尾，避免直接 complete 后异步派发状态不一致
                    deferred.setResult(null);
                } catch (Exception ignored) {
                    try {
                        asyncContext.complete();
                    } catch (Exception alsoIgnored) {
                        // 客户端已断开时 complete 可能抛 IllegalStateException，忽略即可
                    }
                }
            }
        }
    }

    @Override
    public CallControlCallVO hold(String callId) {
        CallControlCallVO call = requireBridged(callId, "保持");
        synchronized (call) {
            if (Boolean.TRUE.equals(call.getHeld())) {
                return copy(call);
            }
            // ARI 通道级保持：不拆桥，客户侧无断音；ARI 不可用时回退 AMI Redirect
            if (Boolean.TRUE.equals(ariProperties.getEnabled()) && tryAriHold(call)) {
                markHeld(call);
                emit(call, "HOLD", "ARI 通道级保持，客户腿=" + call.getTargetChannel() + "，坐席腿=" + call.getAgentChannel());
                log.info("[CallControl] ARI 保持成功, call={}, customer={}, agent={}",
                        callId, call.getTargetChannel(), call.getAgentChannel());
                return copy(call);
            }
            holdByAmi(call);
            return copy(call);
        }
    }

    @Override
    public CallControlCallVO unhold(String callId) {
        CallControlCallVO call = requireBridged(callId, "恢复");
        synchronized (call) {
            if (!Boolean.TRUE.equals(call.getHeld())) {
                return copy(call);
            }
            if (Boolean.TRUE.equals(ariProperties.getEnabled()) && tryAriUnhold(call)) {
                markUnheld(call);
                emit(call, "UNHOLD", "ARI 停止保持音并恢复坐席静音");
                return copy(call);
            }
            unholdByAmi(call);
            return copy(call);
        }
    }

    /**
     * ARI 保持：先静音坐席腿，再给客户腿放等待音乐。任一步失败都撤销已做的步骤，返回 false 由调用方回退 AMI。
     */
    private boolean tryAriHold(CallControlCallVO call) {
        boolean agentMuted = false;
        try {
            ariClient.mute(call.getAgentChannel());
            agentMuted = true;
            ariClient.startMoh(call.getTargetChannel());
            return true;
        } catch (Exception e) {
            if (agentMuted) {
                try {
                    ariClient.unmute(call.getAgentChannel());
                } catch (Exception ignore) {
                    // 撤销失败不影响回退，AMI Redirect 会把通道重新带走
                }
            }
            log.warn("[CallControl] ARI 保持失败，回退 AMI Redirect, call={}, err={}", call.getCallId(), e.getMessage());
            return false;
        }
    }

    /**
     * ARI 恢复：停客户腿的等待音乐、解除坐席腿静音。任何失败都确保坐席不再哑，再回退 AMI。
     */
    private boolean tryAriUnhold(CallControlCallVO call) {
        try {
            ariClient.stopMoh(call.getTargetChannel());
            ariClient.unmute(call.getAgentChannel());
            return true;
        } catch (Exception e) {
            try {
                ariClient.unmute(call.getAgentChannel());
            } catch (Exception ignore) {
                // 已经是兜底路径，再失败只能靠 AMI 恢复
            }
            log.warn("[CallControl] ARI 恢复失败，回退 AMI Redirect, call={}, err={}", call.getCallId(), e.getMessage());
            return false;
        }
    }

    private void markHeld(CallControlCallVO call) {
        call.setHeld(Boolean.TRUE);
        call.setHeldAt(now());
        call.setStatus(STATUS_HOLD);
        call.setDetail("已保持，客户听等待音乐");
    }

    private void markUnheld(CallControlCallVO call) {
        call.setHeld(Boolean.FALSE);
        call.setHeldAt(null);
        call.setStatus(STATUS_ANSWERED);
        call.setDetail("已恢复通话");
    }

    /**
     * 旧版保持：两条腿一次 Redirect 到等待上下文，会拆桥并有 100–300ms 断音，仅作 ARI 不可用时的兜底。
     */
    private void holdByAmi(CallControlCallVO call) {
        String customerChannel = call.getTargetChannel();
        String agentChannel = call.getAgentChannel();
        // 两条腿必须一次重定向：只动一条时 Asterisk 会拆桥，另一条腿回到拨号计划下一条 Hangup。
        RedirectAction action = new RedirectAction();
        action.setChannel(customerChannel);
        action.setContext(HOLD_CUSTOMER_CONTEXT);
        action.setExten(call.getCallId());
        action.setPriority(1);
        action.setExtraChannel(agentChannel);
        action.setExtraContext(HOLD_AGENT_CONTEXT);
        action.setExtraExten(call.getCallId());
        action.setExtraPriority(1);
        requireSuccess(action, "保持");

        markHeld(call);
        emit(call, "HOLD", "客户腿=" + customerChannel + "，坐席腿=" + agentChannel);
        log.info("[CallControl] 保持成功(AMI), call={}, customer={}, agent={}", call.getCallId(), customerChannel, agentChannel);
    }

    /**
     * 旧版恢复：两条腿进等待后由 AMI Bridge 重新桥接，仅作 ARI 不可用时的兜底。
     */
    private void unholdByAmi(CallControlCallVO call) {
        RedirectAction action = new RedirectAction();
        action.setChannel(call.getTargetChannel());
        action.setContext(RESUME_CONTEXT);
        action.setExten(call.getCallId());
        action.setPriority(1);
        action.setExtraChannel(call.getAgentChannel());
        action.setExtraContext(RESUME_CONTEXT);
        action.setExtraExten(call.getCallId());
        action.setExtraPriority(1);
        requireSuccess(action, "恢复");

        // 两条腿进入 Wait 之后要一点时间完成重定向，立刻 Bridge 会撞上通道还在切换。
        sleepQuietly(250L);
        requireSuccess(new BridgeAction(call.getAgentChannel(), call.getTargetChannel()), "恢复桥接");

        markUnheld(call);
        emit(call, "UNHOLD", "重新桥接坐席腿与被叫腿");
    }

    @Override
    public MonitorTicketVO createMonitorTicket(MonitorTicketApplyDTO request) {
        String mode = normalizeMonitorMode(request.getMode());
        // 申请人必填：holder 落库才有审计对象，也能杜维用别人的坐席号申请监听
        CallcenterAssert.notNull(request.getOperator(), CallcenterError.Business, "缺少申请人，无法下发监听票据");
        CallSeatDO supervisor = callSeatDao.getById(request.getSupervisorSeat());
        CallcenterAssert.notNull(supervisor, CallcenterError.Business, "主管坐席不存在");
        CallcenterAssert.isTrue(Boolean.TRUE.equals(supervisor.getEnabled()),
                CallcenterError.Business, "主管坐席已停用，不能监听");
        // 票据只能为本人坐席申请：坐席绑定的系统用户必须就是申请人
        CallcenterAssert.isTrue(Objects.equals(supervisor.getUserId(), request.getOperator()),
                CallcenterError.Business, "只能为自己绑定的坐席申请监听票据");
        // 目标通话要真实存在且已接通，才能拿目标坐席做同组校验
        CallControlCallVO call = requireBridged(request.getCallId(), "申请监听票据");
        requireSameSkillGroup(supervisor, call.getSeatId());
        CallMonitorTicketDO ticket = new CallMonitorTicketDO()
                .setCode(UUID.randomUUID().toString().replace("-", ""))
                .setCallId(request.getCallId())
                .setMode(mode)
                .setSupervisorSeat(request.getSupervisorSeat())
                .setHolder(request.getOperator())
                .setStatus(0)
                .setExpireTime(new Date(System.currentTimeMillis() + MONITOR_TICKET_TTL_MS));
        monitorTicketDao.save(ticket);
        log.info("[CallControl] 监听票据已下发 code={}, call={}, seat={}, mode={}",
                ticket.getCode(), ticket.getCallId(), ticket.getSupervisorSeat(), mode);
        MonitorTicketVO vo = new MonitorTicketVO();
        vo.setCode(ticket.getCode());
        vo.setCallId(ticket.getCallId());
        vo.setMode(mode);
        vo.setSupervisorSeat(ticket.getSupervisorSeat());
        vo.setExpireTime(ticket.getExpireTime());
        return vo;
    }

    @Override
    public CallControlCallVO monitor(String callId, String mode, Long supervisorSeat, String ticketCode) {
        CallControlCallVO call = requireBridged(callId, "监听");
        // 先确认通话还在、可监听，再核销票据：否则白扣一张票
        requireUsableTicket(callId, mode, supervisorSeat, ticketCode);
        CallcenterAssert.notNull(supervisorSeat, CallcenterError.Business, "缺少主管坐席");
        String spyMode = resolveSpyMode(mode);
        CallSeatDO supervisor = callSeatDao.getById(supervisorSeat);
        CallcenterAssert.notNull(supervisor, CallcenterError.Business, "主管坐席不存在");
        String endpoint = resolveAgentEndpoint(supervisor, "auto");

        // 同一通话重复监听（例如从 listen 切 whisper）时先收旧监听腿，避免多条 ChanSpy 并存占线
        synchronized (call) {
            closeMonitorLeg(call);
        }

        // 先振铃主管终端，接听后进入监听上下文；监听是主管侧的动作，坐席与客户都不需要协商。
        OriginateAction action = new OriginateAction();
        action.setActionId(SPY_ACTION_PREFIX + callId);
        action.setChannel("PJSIP/" + endpoint);
        action.setContext(SPY_CONTEXT);
        action.setExten("s");
        action.setPriority(1);
        action.setCallerId(supervisor.getExtension());
        action.setTimeout(30000L);
        action.setAsync(Boolean.TRUE);
        Map<String, String> variables = new HashMap<>(4);
        variables.put("SPY_TARGET", call.getAgentChannel());
        variables.put("SPY_MODE", spyMode);
        action.setVariables(variables);
        requireSuccess(action, "监听");

        synchronized (call) {
            call.setMonitorMode(mode);
            call.setDetail("主管 " + supervisor.getSeatNo() + " 进入监听: " + mode);
            emit(call, "MONITOR", "主管=" + supervisor.getSeatNo() + ", 目标=" + call.getAgentChannel()
                    + ", 模式=" + spyMode);
        }
        log.info("[CallControl] 监听已下发, call={}, supervisor={}, mode={}, target={}",
                callId, supervisor.getSeatNo(), spyMode, call.getAgentChannel());
        return copy(call);
    }

    @Override
    public List<CallControlCallVO> live(Long seatId) {
        if (seatId == null) {
            return calls(false);
        }
        CallSeatDO seat = callSeatDao.getById(seatId);
        if (seat == null || Fc.isBlank(seat.getExtension())) {
            return new ArrayList<>();
        }
        // seatId 是公开主键，跨租户指定他人坐席一律视为查不到
        if (!TenantScope.isCurrentTenant(seat.getTenantCode())) {
            log.warn("[CallControl] 拒绝跨租户查询在途通话, seat={}, tenant={}", seatId, seat.getTenantCode());
            return new ArrayList<>();
        }
        List<String> endpoints = collectEndpoints(seat);
        List<String> channels = listChannelNames();
        List<CallControlCallVO> result = new ArrayList<>();
        // Originate / 会议这类会话在 calls 里已有完整上下文（被叫号码、状态、第三方腿），
        // 直接返回它，别让同一物理通道又被 attachLive 造出一条 live- 影子会话：
        // 否则页面会看到两条重复行、状态还停在"振铃中"，挂断也拿不到被叫号码。
        Set<String> ownedChannels = new HashSet<>();
        for (CallControlCallVO call : calls.values()) {
            if (!TenantScope.isCurrentTenant(call.getTenantCode())) {
                continue;
            }
            if (isTerminal(call.getStatus()) || call.getCallId().startsWith(LIVE_CALL_ID_PREFIX)) {
                continue;
            }
            if (call.getSeatId() == null || !call.getSeatId().equals(seatId)) {
                continue;
            }
            result.add(copy(call));
            if (Fc.isNotBlank(call.getAgentChannel())) {
                ownedChannels.add(call.getAgentChannel());
            }
        }
        for (String channel : channels) {
            if (ownedChannels.contains(channel)) {
                continue;
            }
            for (String endpoint : endpoints) {
                if (Fc.isBlank(endpoint) || !channel.startsWith("PJSIP/" + endpoint + "-")) {
                    continue;
                }
                result.add(attachLive(seat, channel));
                break;
            }
        }
        return result;
    }

    /**
     * 呼入通话没有 Originate 会话，只能靠 core show channels 找到坐席通道，再用 BRIDGEPEER 取对端。
     * 反复调用时复用同一 callId，避免每次刷新都造一个新会话。
     */
    private CallControlCallVO attachLive(CallSeatDO seat, String agentChannel) {
        String callId = LIVE_CALL_ID_PREFIX + seat.getId() + "-" + channelSuffix(agentChannel);
        CallControlCallVO call = calls.get(callId);
        if (call == null) {
            call = new CallControlCallVO();
            call.setCallId(callId);
            call.setSeatId(seat.getId());
            call.setSeatNo(seat.getSeatNo());
            call.setSeatName(seat.getName());
            call.setExtension(seat.getExtension());
            call.setTenantCode(seat.getTenantCode());
            call.setAgentChannel(agentChannel);
            call.setCreatedAt(now());
            calls.put(callId, call);
            bindChannel(callId, agentChannel, call);
        }
        String peer = readVar(agentChannel, "BRIDGEPEER");
        synchronized (call) {
            call.setAgentChannel(agentChannel);
            if (Fc.isNotBlank(peer)) {
                call.setTargetChannel(peer);
                bindChannel(callId, peer, call);
                if (call.getAnsweredAt() == null) {
                    call.setAnsweredAt(now());
                }
                if (!STATUS_HOLD.equals(call.getStatus())) {
                    call.setStatus(STATUS_ANSWERED);
                }
                call.setDetail("呼入通话，对端=" + peer);
            } else if (!STATUS_HOLD.equals(call.getStatus()) && !isTerminal(call.getStatus())) {
                call.setStatus(STATUS_RINGING);
                call.setDetail("坐席通道已建立，尚未桥接");
            }
        }
        return copy(call);
    }

    private List<String> collectEndpoints(CallSeatDO seat) {
        List<String> endpoints = new ArrayList<>(3);
        if (Fc.isNotBlank(seat.getEndpointId())) {
            endpoints.add(seat.getEndpointId());
        }
        try {
            String physical = extensionProvisioner.getCredential(seat.getExtension(), seat.getTenantCode()).getEndpointId();
            if (Fc.isNotBlank(physical) && !endpoints.contains(physical)) {
                endpoints.add(physical);
            }
        } catch (Exception exception) {
            log.warn("[CallControl] 读取坐席物理端点失败, seat={}, extension={}: {}",
                    seat.getId(), seat.getExtension(), exception.getMessage());
        }
        String web = extensionProvisioner.webEndpointId(seat.getExtension(), seat.getTenantCode());
        if (Fc.isNotBlank(web) && !endpoints.contains(web)) {
            endpoints.add(web);
        }
        return endpoints;
    }

    private List<String> listChannelNames() {
        List<String> channels = new ArrayList<>();
        ManagerConnection connection = requireConnection();
        try {
            ResponseEvents responseEvents = connection.sendEventGeneratingAction(new CoreShowChannelsAction(), 3000L);
            for (ResponseEvent responseEvent : responseEvents.getEvents()) {
                if (responseEvent instanceof CoreShowChannelEvent channelEvent && Fc.isNotBlank(channelEvent.getChannel())) {
                    channels.add(channelEvent.getChannel());
                }
            }
        } catch (Exception exception) {
            log.warn("[CallControl] 读取通道列表失败: {}", exception.getMessage());
        }
        return channels;
    }

    private String readVar(String channel, String name) {
        ManagerConnection connection = requireConnection();
        try {
            ManagerResponse response = connection.sendAction(new GetVarAction(channel, name), 3000L);
            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                return "";
            }
            return Fc.toStr(response.getAttribute("Value"), "");
        } catch (Exception exception) {
            log.warn("[CallControl] 读取通道变量失败, channel={}, name={}: {}", channel, name, exception.getMessage());
            return "";
        }
    }

    private CallControlCallVO requireBridged(String callId, String scene) {
        CallControlCallVO call = calls.get(callId);
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话不存在: " + callId);
        assertOwned(call);
        CallcenterAssert.isTrue(!isTerminal(call.getStatus()), CallcenterError.Business, "通话已结束，无法" + scene);
        synchronized (call) {
            CallcenterAssert.isTrue(STATUS_ANSWERED.equals(call.getStatus()) || STATUS_HOLD.equals(call.getStatus()),
                    CallcenterError.Business, "只有已接通的通话才能" + scene);
            CallcenterAssert.isTrue(Fc.isNotBlank(call.getAgentChannel()) && Fc.isNotBlank(call.getTargetChannel()),
                    CallcenterError.Business, "通话缺少坐席腿或被叫腿，无法" + scene);
        }
        return call;
    }

    private CallControlCallVO requireStatus(String callId, String status, String scene) {
        CallControlCallVO call = calls.get(callId);
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话不存在: " + callId);
        assertOwned(call);
        CallcenterAssert.isTrue(status.equals(call.getStatus()), CallcenterError.Business,
                "当前通话状态为 " + call.getStatus() + "，无法" + scene);
        return call;
    }

    /**
     * 内存会话归属校验：所有 HTTP 入口（操作/查询）都必须先确认会话属于当前令牌租户，
     * 否则知道 callId 就能跨租户读详情、挂断、转接。AMI 回调线程没有租户上下文，不走这里。
     */
    private void assertOwned(CallControlCallVO call) {
        CallcenterAssert.isTrue(TenantScope.isCurrentTenant(call.getTenantCode()),
                CallcenterError.Business, "通话不存在");
    }

    /**
     * 咨询转只接受正常两方通话：保持中先恢复，已经在咨询/会议里不能再叠一层。
     */
    private CallControlCallVO requireTwoParty(String callId, String scene) {
        CallControlCallVO call = requireStatus(callId, STATUS_ANSWERED, scene);
        synchronized (call) {
            CallcenterAssert.isTrue(!Boolean.TRUE.equals(call.getHeld()), CallcenterError.Business,
                    "通话保持中，先恢复再" + scene);
            CallcenterAssert.isTrue(Fc.isNotBlank(call.getAgentChannel()) && Fc.isNotBlank(call.getTargetChannel()),
                    CallcenterError.Business, "通话缺少坐席腿或被叫腿，无法" + scene);
        }
        return call;
    }

    /**
     * 客户进保持音乐，坐席进咨询会议；被咨询方接听后与坐席在同一房间，客户听不到。
     */
    private void redirectConsultingLegs(CallControlCallVO call, String room) {
        RedirectAction action = new RedirectAction();
        action.setChannel(call.getTargetChannel());
        action.setContext(HOLD_CUSTOMER_CONTEXT);
        action.setExten(call.getCallId());
        action.setPriority(1);
        action.setExtraChannel(call.getAgentChannel());
        action.setExtraContext(CONF_ENTER_CONTEXT);
        action.setExtraExten(room);
        action.setExtraPriority(1);
        requireSuccess(action, "咨询转进入会议");
    }

    /**
     * 三方会议：客户与坐席一起进临时会议，谁都不留在原桥里。
     */
    private void redirectBothToConference(CallControlCallVO call, String room) {
        RedirectAction action = new RedirectAction();
        action.setChannel(call.getTargetChannel());
        action.setContext(CONF_ENTER_CONTEXT);
        action.setExten(room);
        action.setPriority(1);
        action.setExtraChannel(call.getAgentChannel());
        action.setExtraContext(CONF_ENTER_CONTEXT);
        action.setExtraExten(room);
        action.setExtraPriority(1);
        requireSuccess(action, "三方会议进入房间");
    }

    /**
     * 把第三方拨进指定会议房间。Local 通道的 B 腿继续走 from-internal，因此分机和外线都能用。
     */
    private ThirdLeg originateThird(CallControlCallVO call, String target, String room) {
        String actionId = THIRD_ACTION_PREFIX + call.getCallId();
        OriginateAction action = new OriginateAction();
        action.setActionId(actionId);
        action.setChannel("Local/" + target + "@from-internal");
        action.setContext(CONF_ENTER_CONTEXT);
        action.setExten(room);
        action.setPriority(1);
        action.setCallerId(Fc.isBlank(call.getExtension()) ? "itxinfei-callcenter" : call.getExtension());
        action.setTimeout(30000L);
        action.setAsync(Boolean.TRUE);
        action.setAccount(actionId);
        Map<String, String> variables = new HashMap<>(2);
        CallSeatDO seat = call.getSeatId() == null ? null : callSeatDao.getById(call.getSeatId());
        variables.put("TENANT_ID", seat == null || Fc.isBlank(seat.getTenantCode()) ? "000000" : seat.getTenantCode());
        action.setVariables(variables);

        ManagerResponse response = requireSuccess(action, "呼叫" + THIRD_CALLER_PREFIX);
        String channel = response.getAttribute("Channel");
        String uniqueId = response.getUniqueId();
        if (Fc.isBlank(channel) || Fc.isBlank(uniqueId)) {
            String[] fromChannels = findChannelByActionId(actionId);
            if (Fc.isBlank(channel)) {
                channel = fromChannels[0];
            }
            if (Fc.isBlank(uniqueId)) {
                uniqueId = fromChannels[1];
            }
        }
        if (Fc.isNotBlank(channel)) {
            bindChannel(call.getCallId(), channel, call);
        }
        if (Fc.isNotBlank(uniqueId)) {
            callIdByChannelKey.put(uniqueId, call.getCallId());
        }
        return new ThirdLeg(channel, uniqueId);
    }

    /**
     * 取消咨询、结束会议、呼叫失败都回到这里：先把两条腿同时送进 resume，再 Bridge。
     */
    private void restoreTwoParty(CallControlCallVO call, String detail) {
        CallcenterAssert.isTrue(Fc.isNotBlank(call.getAgentChannel()) && Fc.isNotBlank(call.getTargetChannel()),
                CallcenterError.Business, "缺少坐席腿或被叫腿，无法恢复双方通话");
        RedirectAction action = new RedirectAction();
        action.setChannel(call.getTargetChannel());
        action.setContext(RESUME_CONTEXT);
        action.setExten(call.getCallId());
        action.setPriority(1);
        action.setExtraChannel(call.getAgentChannel());
        action.setExtraContext(RESUME_CONTEXT);
        action.setExtraExten(call.getCallId());
        action.setExtraPriority(1);
        try {
            requireSuccess(action, "恢复双方通话");
        } catch (RuntimeException exception) {
            // 与下方 Bridge 同口径：AMI 响应超时 ≠ 命令未执行，Asterisk 可能已把两腿送进 resume。
            // 此时继续走 Bridge 并以后续事件为准；若直接抛出，两腿可能停在 [hold-resume] 的 Wait(3600) 最长 1 小时。
            if (!Fc.toStr(exception.getMessage(), "").contains("Timeout waiting for response")) {
                throw exception;
            }
            log.warn("[CallControl] 恢复双方通话 AMI 响应超时，等待 Bridge/事件确认, call={}", call.getCallId());
        }
        sleepQuietly(250L);
        try {
            requireSuccess(new BridgeAction(call.getAgentChannel(), call.getTargetChannel()), "恢复桥接");
        } catch (RuntimeException exception) {
            // Asterisk 已经在 Bridge 事件里把两路桥好时，AMI 的 Bridge 响应可能超时；
            // 这种情况不能把已经恢复的通话又报成 500，后续以 Bridge 事件为准。
            if (!Fc.toStr(exception.getMessage(), "").contains("Timeout waiting for response to Bridge")) {
                throw exception;
            }
            log.warn("[CallControl] 恢复桥接 AMI 响应超时，等待 Bridge 事件确认, call={}", call.getCallId());
        }
        clearBridgeExtras(call);
        call.setStatus(STATUS_ANSWERED);
        call.setHeld(Boolean.FALSE);
        call.setHeldAt(null);
        // 第三方 Local 的挂断事件可能已先把 endedAt 写上；恢复成功后必须清掉，否则这通电话在 CDR 里会被当成已结束。
        call.setEndedAt(null);
        call.setDetail(detail);
        emit(call, "RESTORED", detail);
        log.info("[CallControl] 已恢复双方通话, call={}, customer={}, agent={}",
                call.getCallId(), call.getTargetChannel(), call.getAgentChannel());
    }

    /**
     * 失败回滚不能把原始异常盖掉：恢复失败只记录，外层照旧抛 Originate 的真实原因。
     */
    private void recoverTwoParty(CallControlCallVO call, String detail) {
        try {
            restoreTwoParty(call, detail);
        } catch (Exception exception) {
            call.setDetail(detail + "；恢复失败: " + exception.getMessage());
            log.error("[CallControl] 咨询/会议失败后恢复双方通话失败, call={}: {}",
                    call.getCallId(), exception.getMessage(), exception);
        }
    }

    private void clearBridgeExtras(CallControlCallVO call) {
        call.setThirdTarget(null);
        call.setThirdChannel(null);
        call.setThirdJoined(null);
        call.setRoom(null);
        call.setMonitorMode(null);
        call.setConsultDetail(null);
    }

    private String newConferenceRoom() {
        return "itxinfei-callcenter_c_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    /**
     * 挂断监听腿：ChanSpy 通道不会随目标通话结束自动退出（实测源腿销毁后仍长期 Up），
     * 必须由会话生命周期显式回收，否则监听方一直占线。幂等，需在 call 锁内调用。
     */
    private void closeMonitorLeg(CallControlCallVO call) {
        if (call == null || Fc.isBlank(call.getSpyChannel())) {
            return;
        }
        String spyChannel = call.getSpyChannel();
        call.setSpyChannel(null);
        sendHangupQuietly(spyChannel);
        log.info("[CallControl] 监听腿已回收, call={}, channel={}", call.getCallId(), spyChannel);
    }

    private void sendHangupQuietly(String channel) {
        if (Fc.isBlank(channel)) {
            return;
        }
        try {
            ManagerResponse response = sendHangup(channel);
            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                log.warn("[CallControl] 挂断通道失败, channel={}, response={}",
                        channel, response == null ? "空响应" : response.getMessage());
            }
        } catch (RuntimeException exception) {
            log.warn("[CallControl] 挂断通道 AMI 请求异常, channel={}: {}", channel, exception.getMessage());
        }
    }

    private record ThirdLeg(String channel, String uniqueId) {
    }

    /**
     * 监听资格：主管坐席必须与目标坐席在同一个技能组，避免跨组滥听。
     * <p>任一方没有配置技能组时无法判定，放行但记一条告警，宁可少拦也不能把正常主管挡在门外——
     * 真正的硬约束是上面的「票据只能为本人坐席申请」，这里只是缩小可监听范围。</p>
     */
    private void requireSameSkillGroup(CallSeatDO supervisor, Long targetSeatId) {
        if (Fc.notNull(targetSeatId) && !Objects.equals(targetSeatId, supervisor.getId())) {
            Set<Long> supervisorSkills = skillIdsOf(supervisor.getId());
            Set<Long> targetSkills = skillIdsOf(targetSeatId);
            if (!supervisorSkills.isEmpty() && !targetSkills.isEmpty()) {
                supervisorSkills.retainAll(targetSkills);
                CallcenterAssert.isTrue(!supervisorSkills.isEmpty(), CallcenterError.Business,
                        "主管与目标坐席不在同一技能组，不能监听");
                return;
            }
            log.warn("[CallControl] 监听同组校验缺少技能组数据，放行并留痕: supervisor={}, target={}",
                    supervisor.getId(), targetSeatId);
        }
    }

    private Set<Long> skillIdsOf(Long seatId) {
        return callSeatSkillDao.listBySeat(seatId).stream()
                .map(CallSeatSkillDO::getSkillId)
                .filter(Fc::notNull)
                .collect(java.util.stream.Collectors.toSet());
    }

    private String resolveSpyMode(String mode) {
        return switch (normalizeMonitorMode(mode)) {
            case "whisper" -> SPY_MODE_WHISPER;
            case "barge" -> SPY_MODE_BARGE;
            default -> SPY_MODE_LISTEN;
        };
    }

    /**
     * 规范监听模式：留空按 listen，只接受 listen/whisper/barge，非法直接拒绝。
     */
    private String normalizeMonitorMode(String mode) {
        String value = Fc.isBlank(mode) ? "listen" : mode.trim().toLowerCase();
        if (!List.of("listen", "whisper", "barge").contains(value)) {
            throw new CallcenterException("不支持的监听模式: " + mode);
        }
        return value;
    }

    /**
     * 校验并核销监听票据：一次一密、5 分钟时效、四要素（通话/模式/主管坐席/码）必须匹配。
     *
     * <p>包级可见，单测直接打这条路径，不必拉起 AMI。</p>
     */
    void requireUsableTicket(String callId, String mode, Long supervisorSeat, String ticketCode) {
        CallcenterAssert.isTrue(Fc.isNotBlank(ticketCode), CallcenterError.Business, "缺少监听票据");
        CallMonitorTicketDO ticket = monitorTicketDao.getByCode(ticketCode.trim());
        CallcenterAssert.notNull(ticket, CallcenterError.Business, "监听票据不存在");
        CallcenterAssert.isTrue(Integer.valueOf(0).equals(ticket.getStatus()), CallcenterError.Business,
                Integer.valueOf(1).equals(ticket.getStatus()) ? "监听票据已使用" : "监听票据已过期");
        if (ticket.getExpireTime() != null && ticket.getExpireTime().before(new Date())) {
            monitorTicketDao.markExpired(ticket.getId());
            throw new CallcenterException("监听票据已过期");
        }
        boolean matched = callId.equals(ticket.getCallId())
                && Objects.equals(supervisorSeat, ticket.getSupervisorSeat())
                && normalizeMonitorMode(mode).equals(ticket.getMode());
        CallcenterAssert.isTrue(matched, CallcenterError.Business, "票据与监听请求不匹配");
        // CAS 核销：并发下只有一个请求能拿到这张票
        CallcenterAssert.isTrue(monitorTicketDao.consume(ticket.getId()),
                CallcenterError.Business, "监听票据已被使用");
    }

    private ManagerResponse requireSuccess(AbstractManagerAction action, String scene) {
        ManagerConnection connection = requireConnection();
        try {
            ManagerResponse response = connection.sendAction(action, 5000L);
            CallcenterAssert.isTrue(response != null && "Success".equalsIgnoreCase(response.getResponse()),
                    CallcenterError.Business, scene + "被 Asterisk 拒绝: "
                            + (response == null ? "空响应" : Fc.toStr(response.getMessage(), "未知原因")));
            return response;
        } catch (Exception exception) {
            if (exception instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(scene + "下发失败: " + exception.getMessage(), exception);
        }
    }

    private ManagerConnection requireConnection() {
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "AMI 连接未就绪");
        }
        return connection;
    }

    private String channelSuffix(String channel) {
        int dash = channel.lastIndexOf('-');
        return dash > 0 ? channel.substring(dash + 1) : channel;
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public List<CallControlCallVO> calls(boolean includeEnded) {
        return calls.values().stream()
                .filter(call -> TenantScope.isCurrentTenant(call.getTenantCode()))
                .filter(call -> includeEnded || !isTerminal(call.getStatus()))
                .sorted(Comparator.comparing(CallControlCallVO::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::copy)
                .toList();
    }

    @Override
    public CallControlCallVO call(String callId) {
        CallControlCallVO call = calls.get(callId);
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话不存在");
        assertOwned(call);
        return copy(call);
    }

    @Override
    public CallControlEventPageVO events(long afterId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        CallControlEventPageVO page = new CallControlEventPageVO();
        page.setLastId(afterId);
        synchronized (events) {
            for (CallControlEventVO event : events) {
                // 事件队列是全局的，轮询只能看到本租户事件
                if (!TenantScope.isCurrentTenant(event.getTenantCode())) {
                    continue;
                }
                if (event.getId() <= afterId) {
                    continue;
                }
                if (page.getEvents().size() >= safeLimit) {
                    break;
                }
                page.getEvents().add(event);
                page.setLastId(event.getId());
            }
        }
        return page;
    }

    @Override
    public void onOriginateResponse(String actionId, boolean success, String channel, String uniqueId,
                                    Integer reason, String detail) {
        if (actionId == null) {
            return;
        }
        if (actionId.startsWith(THIRD_ACTION_PREFIX)) {
            onThirdOriginateResponse(actionId.substring(THIRD_ACTION_PREFIX.length()),
                    success, channel, uniqueId, reason, detail);
            return;
        }
        if (actionId.startsWith(SPY_ACTION_PREFIX)) {
            onSpyOriginateResponse(actionId.substring(SPY_ACTION_PREFIX.length()),
                    success, channel, reason, detail);
            return;
        }
        if (!actionId.startsWith(ACTION_ID_PREFIX)) {
            return;
        }
        String callId = actionId.substring(ACTION_ID_PREFIX.length());
        CallControlCallVO call = calls.get(callId);
        if (call == null) {
            return;
        }
        synchronized (call) {
            if (!success) {
                if (!STATUS_FAILED.equals(call.getStatus())) {
                    failLocked(call, "Originate 失败, reason=" + reason + ", " + Fc.toStr(detail, ""));
                }
                return;
            }
            boolean changed = false;
            // 仅当坐席腿尚未确定时回填；异步 Originate 的响应可能晚于 DialEnd 到达，
            // 此时 Channel 已变成被叫腿（实测同一次 originate 会收到第二条带被叫腿
            // UniqueId 的响应）。若覆盖，agent 与 target 会变成同一条通道，导致保持/
            // 盲转报 ExtraChannel = channel ... bad things will happen to asterisk。
            boolean sameLeg = Fc.isBlank(uniqueId)
                    || Fc.isBlank(call.getLinkedId())
                    || uniqueId.equals(call.getLinkedId());
            if (Fc.isNotBlank(channel) && Fc.isBlank(call.getAgentChannel()) && sameLeg) {
                bindChannel(callId, channel, call);
                call.setAgentChannel(channel);
                changed = true;
            } else if (Fc.isNotBlank(channel) && !channel.equals(call.getAgentChannel())) {
                log.warn("忽略迟到/异链路的 Originate 响应: channel={}, uniqueId={}, call={}",
                        channel, uniqueId, callId);
            }
            if (Fc.isNotBlank(uniqueId) && Fc.isBlank(call.getLinkedId())) {
                callIdByChannelKey.put(uniqueId, callId);
                call.setLinkedId(uniqueId);
                changed = true;
            }
            if (changed || STATUS_ORIGINATING.equals(call.getStatus()) && Fc.isBlank(call.getDetail())) {
                call.setDetail("坐席通道已创建");
                emit(call, "ORIGINATE_RESPONSE", "坐席通道=" + Fc.toStr(channel, "")
                        + ", uniqueId=" + Fc.toStr(uniqueId, ""));
            }
        }
    }

    /**
     * 第三方 Originate 的完成事件。异步 Originate 的 Success 响应经常不带 Channel，
     * 但 OriginateResponse 事件会带真实通道，因此第三方通道以这个事件为准回填。
     */
    private void onThirdOriginateResponse(String callId, boolean success, String channel, String uniqueId,
                                          Integer reason, String detail) {
        CallControlCallVO call = calls.get(callId);
        if (call == null) {
            return;
        }
        synchronized (call) {
            if (!success) {
                call.setThirdJoined(Boolean.FALSE);
                call.setDetail("被咨询方未接通: " + Fc.toStr(detail, "") + (reason == null ? "" : " (" + reason + ")"));
                emit(call, "THIRD_FAILED", "third=" + Fc.toStr(call.getThirdTarget(), "") + ", reason=" + reason);
                return;
            }
            if (Fc.isBlank(channel)) {
                return;
            }
            // 与主 Originate 同口径：Unique Id 与已记录链路不一致的迟到响应不参与回填，
            // 避免把第三方通道写成其他腿；同链路时保留覆盖语义（第三方 Local 通道名靠此刷新）。
            boolean sameLeg = Fc.isBlank(uniqueId)
                    || Fc.isBlank(call.getLinkedId())
                    || uniqueId.equals(call.getLinkedId());
            if (!sameLeg) {
                log.warn("忽略异链路的第三方 Originate 响应: channel={}, uniqueId={}, call={}",
                        channel, uniqueId, callId);
                return;
            }
            bindChannel(callId, channel, call);
            call.setThirdChannel(channel);
            if (Fc.isNotBlank(uniqueId)) {
                callIdByChannelKey.put(uniqueId, callId);
            }
            if (STATUS_CONSULTING.equals(call.getStatus()) || STATUS_CONFERENCE.equals(call.getStatus())) {
                // 这里的 Success 只代表 Local 腿已被拉起，不代表第三方话机已接听；
                // 真正的 THIRD_ANSWERED 交给 DialEnd=ANSWER，避免前端收到两条重复事件。
                call.setConsultDetail("第三方呼叫中: " + call.getThirdTarget());
            }
        }
    }

    /**
     * 监听腿发起结果：异步 OriginateResponse 带回真实通道后记录，供通话收尾/换模式时回收。
     * <p>
     * 监听腿不是客户/坐席腿，刻意不进 bindChannel，避免它的挂断事件把整通通话误判为结束。
     */
    private void onSpyOriginateResponse(String callId, boolean success, String channel,
                                        Integer reason, String detail) {
        CallControlCallVO call = calls.get(callId);
        if (call == null) {
            return;
        }
        synchronized (call) {
            if (!success) {
                log.warn("[CallControl] 监听腿发起失败, call={}, reason={}, {}", callId, reason, Fc.toStr(detail, ""));
                call.setDetail("监听腿发起失败: " + Fc.toStr(detail, ""));
                return;
            }
            if (Fc.isBlank(channel)) {
                return;
            }
            call.setSpyChannel(channel);
            log.info("[CallControl] 监听腿已建立, call={}, channel={}", callId, channel);
            if (isTerminal(call.getStatus())) {
                // 挂断先于 OriginateResponse 到达：立即回收，防止监听腿残留占线
                closeMonitorLeg(call);
            }
        }
    }

    @Override
    public void onDialBegin(String linkedId, String targetChannel, String targetUniqueId, String dialString) {
        CallControlCallVO call = find(linkedId, targetUniqueId, targetChannel);
        if (call == null) {
            return;
        }
        synchronized (call) {
            // 坐席腿自己也会产生 DialBegin/DialEnd；它不是被叫，不能把整通电话提前标成接通。
            if (Fc.isNotBlank(targetChannel) && targetChannel.equals(call.getAgentChannel())) {
                return;
            }
            // 第三方的 Local 通道也会产生 DialBegin，不能覆盖客户腿。
            if (Fc.isNotBlank(targetChannel) && targetChannel.equals(call.getThirdChannel())) {
                return;
            }
            // 客户腿已经确定后，后续 DialBegin 只可能是第三方（咨询/会议），不能再改客户腿。
            if (Fc.isNotBlank(call.getTargetChannel()) && !call.getTargetChannel().equals(targetChannel)
                    && !STATUS_ORIGINATING.equals(call.getStatus())) {
                return;
            }
            if (Fc.isNotBlank(targetChannel)) {
                bindChannel(call.getCallId(), targetChannel, call);
                call.setTargetChannel(targetChannel);
            }
            if (Fc.isNotBlank(targetUniqueId)) {
                callIdByChannelKey.put(targetUniqueId, call.getCallId());
            }
            if (STATUS_ORIGINATING.equals(call.getStatus())) {
                call.setStatus(STATUS_RINGING);
                call.setDetail("被叫振铃中");
            }
            emit(call, "RINGING", "dialString=" + Fc.toStr(dialString, ""));
        }
    }

    @Override
    public void onDialEnd(String linkedId, String targetChannel, String dialStatus, String accountCode) {
        CallControlCallVO call = find(linkedId, null, targetChannel);
        if (call == null && Fc.isNotBlank(accountCode) && accountCode.startsWith(THIRD_ACTION_PREFIX)) {
            // 第三方 Local 腿的 linkedId 是它自己的，和主通话不同；Originate 的 accountCode
            // 带了 itxinfei-callcenter-third-<callId>，用它兜底找回主会话。
            call = calls.get(accountCode.substring(THIRD_ACTION_PREFIX.length()));
        }
        if (call == null) {
            return;
        }
        synchronized (call) {
            if (Fc.isNotBlank(targetChannel) && targetChannel.equals(call.getAgentChannel())) {
                return;
            }
            if (isThirdLegChannel(targetChannel, call)) {
                // 异步 Originate 的 OriginateResponse 可能晚于 DialEnd，通道为空时在这里补上，
                // 否则后续取消/结束会拿不到第三方通道。
                if (Fc.isBlank(call.getThirdChannel())) {
                    call.setThirdChannel(targetChannel);
                    bindChannel(call.getCallId(), targetChannel, call);
                }
                if ("ANSWER".equalsIgnoreCase(dialStatus)) {
                    call.setDetail("第三方已接听: " + call.getThirdTarget());
                    if (!Boolean.TRUE.equals(call.getThirdAnswerNotified())) {
                        call.setThirdAnswerNotified(Boolean.TRUE);
                        emit(call, "THIRD_ANSWERED", "third=" + call.getThirdTarget());
                    }
                } else if (Fc.isNotBlank(dialStatus)) {
                    call.setDetail("第三方未接通: " + dialStatus);
                    emit(call, "THIRD_FAILED", "third=" + call.getThirdTarget() + ", status=" + dialStatus);
                }
                return;
            }
            // 咨询/会议拉起第三方时，DialEnd 不能把第三方当成客户腿。
            if (Fc.isNotBlank(call.getTargetChannel()) && !call.getTargetChannel().equals(targetChannel)
                    && !STATUS_ORIGINATING.equals(call.getStatus())) {
                return;
            }
            if (Fc.isNotBlank(targetChannel)) {
                bindChannel(call.getCallId(), targetChannel, call);
                call.setTargetChannel(targetChannel);
            }
            if ("ANSWER".equalsIgnoreCase(dialStatus)) {
                if (call.getAnsweredAt() == null) {
                    call.setAnsweredAt(now());
                }
                call.setStatus(STATUS_ANSWERED);
                call.setDetail("被叫已接听");
                emit(call, "ANSWERED", "DialEnd ANSWER");
                return;
            }
            if (Fc.isNotBlank(dialStatus) && !STATUS_ANSWERED.equals(call.getStatus())) {
                failLocked(call, "被叫未接通: " + dialStatus);
            }
        }
    }

    @Override
    public void onBridge(String uniqueId1, String uniqueId2, String channel1, String channel2) {
        CallControlCallVO call = find(null, uniqueId1, channel1);
        if (call == null) {
            call = find(null, uniqueId2, channel2);
        }
        if (call == null) {
            return;
        }
        synchronized (call) {
            if (STATUS_CONSULTING.equals(call.getStatus()) || STATUS_CONFERENCE.equals(call.getStatus())) {
                return;
            }
            if (STATUS_ANSWERED.equals(call.getStatus())) {
                return;
            }
            // 终态（TRANSFERRED/HUNGUP/FAILED）下到来的新桥是「转接后客户与新目标」的桥：
            // 只登记通道用于回收，绝不能把状态拉回 ANSWERED——否则随后到达的坐席腿 HangupEvent
            // 会把会话改成 HUNGUP，API 挂断因此短路，两条通道永久残留（C4a 实测复现）。
            boolean closing = isTerminal(call.getStatus());
            if (Fc.isNotBlank(channel1)) {
                bindChannel(call.getCallId(), channel1, call);
                if (Fc.isBlank(call.getAgentChannel())) {
                    call.setAgentChannel(channel1);
                }
            }
            if (Fc.isNotBlank(channel2)) {
                bindChannel(call.getCallId(), channel2, call);
                if (Fc.isBlank(call.getTargetChannel())) {
                    call.setTargetChannel(channel2);
                }
            }
            if (closing) {
                String newcomer = pickNewcomer(channel1, channel2, call);
                if (Fc.isNotBlank(newcomer)) {
                    call.setTransferredChannel(newcomer);
                }
                log.info("[CallControl] 转接后新桥已登记, call={}, transferred={}, target={}, third={}",
                        call.getCallId(), call.getTransferredChannel(),
                        call.getTargetChannel(), call.getThirdChannel());
                return;
            }
            if (call.getAnsweredAt() == null) {
                call.setAnsweredAt(now());
            }
            call.setStatus(STATUS_ANSWERED);
            call.setDetail("两路已桥接");
            emit(call, "ANSWERED", "Bridge 已建立");
        }
    }

    @Override
    public void onHangup(String linkedId, String uniqueId, String channel, Integer cause, String causeTxt) {
        CallControlCallVO call = find(linkedId, uniqueId, channel);
        if (call == null) {
            return;
        }
        synchronized (call) {
            // 主动回收第三方期间，Local 的 ;1/;2 以及它拉起的 PJSIP 腿都会各来一条 Hangup；
            // 这些都不是整通电话结束，只有客户腿或坐席腿挂断才算。
            if (isClosingThird(channel, call)) {
                return;
            }
            // 咨询转完成后坐席腿的挂断是预期动作；真正的整通结束由客户或第三方挂断触发。
            if (STATUS_TRANSFERRED.equals(call.getStatus())) {
                boolean targetGone = Fc.isNotBlank(call.getTargetChannel()) && call.getTargetChannel().equals(channel);
                boolean thirdGone = Fc.isNotBlank(call.getThirdChannel()) && call.getThirdChannel().equals(channel);
                if (targetGone || thirdGone) {
                    if (targetGone) {
                        sendHangupQuietly(call.getThirdChannel());
                    } else {
                        sendHangupQuietly(call.getTargetChannel());
                    }
                    call.setStatus(STATUS_HUNGUP);
                    // 客户腿或第三方腿挂断，都算用户侧挂机
                    closeMonitorLeg(call);
                    call.setClosedBy("user");
                    call.setHangupCauseText(formatHangupCause(cause, causeTxt));
                    call.setEndedAt(now());
                    call.setDetail("咨询转通话结束: " + Fc.toStr(causeTxt, ""));
                    emit(call, "HUNGUP", "channel=" + Fc.toStr(channel, "") + ", cause="
                            + Fc.toStr(causeTxt, "") + (cause == null ? "" : " (" + cause + ")"));
                }
                return;
            }
            if (isTerminal(call.getStatus())) {
                // 已收尾（多为 API 主动挂断）：迟到的 HangupEvent 仍带回 Asterisk 挂断原因，
                // 交给落库组件补字段；不改状态、不重复推事件、不重判挂断方（事件到达顺序不稳定）。
                closeMonitorLeg(call);
                call.setHangupCauseText(formatHangupCause(cause, causeTxt));
                recordRecorder.refreshClosingInfo(call);
                return;
            }
            if (Fc.isNotBlank(call.getThirdChannel())
                    && (call.getThirdChannel().equals(channel) || sameLocalPair(call.getThirdChannel(), channel))) {
                // Local 通道挂断会同时来两条事件（;1 和 ;2）；第二条不能再把整通电话标成结束。
                // 第三条通道保留在会话里，用于识别同一条 Local 的另一半。
                if (!Boolean.TRUE.equals(call.getThirdJoined())) {
                    return;
                }
                call.setThirdJoined(Boolean.FALSE);
                rememberThirdClosing(call);
                if (STATUS_CONSULTING.equals(call.getStatus())) {
                    call.setDetail("被咨询方已挂断，客户仍在保持；可取消咨询或重新选择");
                } else if (STATUS_CONFERENCE.equals(call.getStatus())) {
                    call.setDetail("第三方已退出，客户与坐席仍在会议；可结束会议恢复两方");
                }
                emit(call, "THIRD_HUNGUP", "third=" + Fc.toStr(call.getThirdTarget(), "") + ", channel=" + channel);
                return;
            }
            if (!STATUS_FAILED.equals(call.getStatus())) {
                call.setStatus(STATUS_HUNGUP);
            }
            closeMonitorLeg(call);
            call.setClosedBy(Fc.isNotBlank(call.getAgentChannel()) && call.getAgentChannel().equals(channel)
                    ? "agent" : "user");
            call.setHangupCauseText(formatHangupCause(cause, causeTxt));
            call.setDetail("挂机: " + Fc.toStr(causeTxt, "") + (cause == null ? "" : " (" + cause + ")"));
            call.setEndedAt(now());
            emit(call, "HUNGUP", "channel=" + Fc.toStr(channel, "") + ", cause="
                    + Fc.toStr(causeTxt, "") + (cause == null ? "" : " (" + cause + ")"));
        }
    }

    @Override
    public void onConfbridgeJoin(String channel, String conference) {
        CallControlCallVO call = find(null, null, channel);
        if (call == null && Fc.isNotBlank(conference)) {
            call = calls.values().stream()
                    .filter(item -> conference.equals(item.getRoom()))
                    .findFirst()
                    .orElse(null);
        }
        if (call == null) {
            return;
        }
        synchronized (call) {
            boolean third = Fc.isNotBlank(call.getThirdChannel()) && call.getThirdChannel().equals(channel);
            if (!third && !(Fc.isNotBlank(conference) && conference.equals(call.getRoom())
                    && !channel.equals(call.getAgentChannel()) && !channel.equals(call.getTargetChannel()))) {
                return;
            }
            if (STATUS_CONSULTING.equals(call.getStatus()) || STATUS_CONFERENCE.equals(call.getStatus())) {
                call.setThirdJoined(Boolean.TRUE);
                call.setConsultDetail("第三方已进入会议");
                call.setDetail(STATUS_CONSULTING.equals(call.getStatus())
                        ? "被咨询方已接听，可完成或取消咨询"
                        : "第三方已入会，三方均可听见");
                emit(call, "THIRD_JOINED", "third=" + Fc.toStr(call.getThirdTarget(), "") + ", channel=" + channel);
            }
        }
    }

    /**
     * Asterisk-Java 的异步 Originate 响应不一定带 Channel/UniqueId，直接读一次
     * core show channels concise。AccountCode 是 actionId，能精确匹配本次外呼。
     */
    private String[] findChannelByActionId(String actionId) {
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            return new String[]{"", ""};
        }
        try {
            // Originate 的 Success 响应可能早于通道真正创建，短轮询几次再判定失败。
            for (int attempt = 0; attempt < 4; attempt++) {
                ResponseEvents responseEvents = connection.sendEventGeneratingAction(new CoreShowChannelsAction(), 3000L);
                for (ResponseEvent responseEvent : responseEvents.getEvents()) {
                    if (!(responseEvent instanceof CoreShowChannelEvent channelEvent)) {
                        continue;
                    }
                    if (actionId.equals(channelEvent.getAccountcode())) {
                        return new String[]{channelEvent.getChannel(), channelEvent.getUniqueid()};
                    }
                }
                Thread.sleep(250L);
            }
            log.info("[CallControl] 通道列表未匹配 actionId={}", actionId);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("[CallControl] 通道列表轮询被中断, actionId={}", actionId);
        } catch (EventTimeoutException exception) {
            log.warn("[CallControl] 读取通道列表超时, actionId={}", actionId);
        } catch (Exception exception) {
            log.warn("[CallControl] 读取通道列表失败, actionId={}: {}", actionId, exception.getMessage());
        }
        return new String[]{"", ""};
    }

    private ManagerResponse sendRedirect(String channel, String target) {
        return sendRedirect(channel, "from-internal", target);
    }

    private ManagerResponse sendRedirect(String channel, String context, String exten) {
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "AMI 连接未就绪");
        }
        try {
            RedirectAction action = new RedirectAction(channel, context, exten, 1);
            return connection.sendAction(action, 3000L);
        } catch (Exception exception) {
            // 请求异常（超时/断连）不是「被 Asterisk 拒绝」；抛出让上层给出真实原因，避免排障被误导
            throw new IllegalStateException("AMI 重定向请求失败: " + exception.getMessage(), exception);
        }
    }

    /**
     * 给通道设置变量（AMI Setvar）。失败只告警，但如果变量是 dialplan 必需项（如 TENANT_ID），
     * 日志必须留下痕迹，否则现场只看到"客户莫名被挂断"。
     */
    private void setChannelVariable(String channel, String name, String value) {
        if (Fc.isBlank(channel) || Fc.isBlank(value)) {
            return;
        }
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            log.warn("[CallControl] AMI 未就绪，跳过设置通道变量 {}={}, channel={}", name, value, channel);
            return;
        }
        try {
            connection.sendAction(new SetVarAction(channel, name, value), 3000L);
        } catch (Exception exception) {
            log.warn("[CallControl] 设置通道变量失败 {}={}, channel={}: {}", name, value, channel, exception.getMessage());
        }
    }

    /**
     * 通话所属租户。会话刚创建时 tenantCode 可能还没回填，退回坐席租户，最后默认 000000。
     */
    private String tenantForCall(CallControlCallVO call) {
        if (Fc.isNotBlank(call.getTenantCode())) {
            return call.getTenantCode();
        }
        CallSeatDO seat = call.getSeatId() == null ? null : callSeatDao.getById(call.getSeatId());
        return seat == null || Fc.isBlank(seat.getTenantCode()) ? "000000" : seat.getTenantCode();
    }

    private ManagerResponse sendHangup(String channel) {
        ManagerConnection connection = managerConnectionProvider.getIfAvailable();
        if (connection == null || connection.getState() != ManagerConnectionState.CONNECTED) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "AMI 连接未就绪");
        }
        try {
            return connection.sendAction(new HangupAction(channel), 3000L);
        } catch (Exception exception) {
            // 同上：异常与「被 Asterisk 拒绝」区分开，调用方需要知道真实原因
            throw new IllegalStateException("AMI 挂断请求失败: " + exception.getMessage(), exception);
        }
    }

    /**
     * 解析坐席终端。auto 优先已注册的 WebRTC，其次 UDP，避免把 H5 坐席拨到未注册的物理端点。
     */
    private String resolveAgentEndpoint(CallSeatDO seat, String device) {
        String web = extensionProvisioner.webEndpointId(seat.getExtension(), seat.getTenantCode());
        String physical = seat.getEndpointId();
        if (Fc.isBlank(physical)) {
            try {
                physical = extensionProvisioner.getCredential(seat.getExtension(), seat.getTenantCode()).getEndpointId();
            } catch (Exception exception) {
                log.warn("[CallControl] 读取物理端点失败, seat={}, extension={}: {}",
                        seat.getId(), seat.getExtension(), exception.getMessage());
            }
        }
        boolean webRegistered = registered(web);
        boolean physicalRegistered = Fc.isNotBlank(physical) && registered(physical);

        if ("web".equals(device)) {
            CallcenterAssert.isTrue(webRegistered, CallcenterError.Business, "坐席 WebRTC 端点未注册，请先打开 H5 软电话");
            return web;
        }
        if ("udp".equals(device)) {
            CallcenterAssert.isTrue(physicalRegistered, CallcenterError.Business, "坐席 UDP 话机未注册，请先登录 SIP 客户端");
            return physical;
        }
        if (webRegistered) {
            return web;
        }
        if (physicalRegistered) {
            return physical;
        }
        CallcenterAssert.isTrue(false, CallcenterError.Business, "坐席终端未注册，请先登录 H5 软电话或 SIP 客户端");
        return web;
    }

    private boolean registered(String endpoint) {
        if (Fc.isBlank(endpoint)) {
            return false;
        }
        ContactsDO contact = contactsDao.getOne(Wrappers.getQueryWrapper()
                .eq(ContactsDO::getEndpoint, endpoint));
        if (contact != null) {
            Long expiration = contact.getExpirationTime();
            if (expiration == null || expiration <= 0 || expiration > Instant.now().getEpochSecond()) {
                return true;
            }
        }
        // 固定端点/模拟器没有 REGISTER，不会生成 ps_contacts，但 ps_aors.contact 已给出可拨 URI。
        // 这里只判断“有静态地址”，是否真正可达交给 Originate 的失败事件。
        AorsDO aor = aorsDao.getById(endpoint);
        return aor != null && Fc.isNotBlank(aor.getContact());
    }

    private CallControlCallVO find(String linkedId, String uniqueId, String channel) {
        Map<String, String> keys = callIdByChannelKey;
        if (Fc.isNotBlank(linkedId) && keys.containsKey(linkedId)) {
            return calls.get(keys.get(linkedId));
        }
        if (Fc.isNotBlank(uniqueId) && keys.containsKey(uniqueId)) {
            return calls.get(keys.get(uniqueId));
        }
        if (Fc.isNotBlank(channel) && keys.containsKey(channel)) {
            return calls.get(keys.get(channel));
        }
        return null;
    }

    /**
     * 挂断原因统一格式（与历史数据一致）：{@code 16 -> Normal Clearing}。
     */
    private String formatHangupCause(Integer cause, String causeTxt) {
        if (cause == null && Fc.isBlank(causeTxt)) {
            return null;
        }
        return cause + " -> " + Fc.toStr(causeTxt, "");
    }

    private void bindChannel(String callId, String channel, CallControlCallVO call) {
        if (Fc.isBlank(channel)) {
            return;
        }
        callIdByChannelKey.put(channel, callId);
        if (Fc.isNotBlank(call.getLinkedId())) {
            callIdByChannelKey.put(call.getLinkedId(), callId);
        }
        // Asterisk 通道名带 -000000xx 后缀，按前缀也放一份，兼容挂机事件只带通道名的情况
        String base = channel;
        int dash = channel.lastIndexOf('-');
        if (dash > 0) {
            base = channel.substring(0, dash);
            callIdByChannelKey.put(base, callId);
        }
    }

    /**
     * 新桥事件里不属于 agent/target/third 的那条腿，即转接后 dialplan 新 Dial 出来的对端腿；
     * 两条腿都已登记（例如客户腿与第三方腿）时返回空，避免把已知腿误记成转接腿。
     */
    private String pickNewcomer(String channel1, String channel2, CallControlCallVO call) {
        boolean firstKnown = isKnownLeg(channel1, call);
        if (firstKnown) {
            return isKnownLeg(channel2, call) ? null : channel2;
        }
        return Fc.isNotBlank(channel1) ? channel1 : channel2;
    }

    private boolean isKnownLeg(String channel, CallControlCallVO call) {
        if (Fc.isBlank(channel)) {
            return false;
        }
        return channel.equals(call.getAgentChannel())
                || channel.equals(call.getTargetChannel())
                || channel.equals(call.getThirdChannel())
                || channel.equals(call.getTransferredChannel());
    }

    private void fail(CallControlCallVO call, String detail) {
        synchronized (call) {
            failLocked(call, detail);
        }
    }

    private void failLocked(CallControlCallVO call, String detail) {
        call.setStatus(STATUS_FAILED);
        closeMonitorLeg(call);
        call.setDetail(detail);
        call.setEndedAt(now());
        emit(call, "FAILED", detail);
    }

    private boolean isTerminal(String status) {
        return STATUS_HUNGUP.equals(status) || STATUS_FAILED.equals(status) || STATUS_TRANSFERRED.equals(status);
    }

    /**
     * 内存会话只保留最近记录，避免长期运行把 callId/通道映射撑爆。
     */
    private void cleanupSessions() {
        if (calls.size() < MAX_RETAINED_CALLS) {
            return;
        }
        List<CallControlCallVO> ended = calls.values().stream()
                .filter(call -> isTerminal(call.getStatus()))
                .sorted(Comparator.comparing(CallControlCallVO::getCreatedAt,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
        int removeCount = Math.max(0, calls.size() - (MAX_RETAINED_CALLS * 4 / 5));
        for (int index = 0; index < Math.min(removeCount, ended.size()); index++) {
            String callId = ended.get(index).getCallId();
            calls.remove(callId);
            recordRecorder.forget(callId);
            callIdByChannelKey.values().removeIf(value -> value.equals(callId));
        }
    }

    private void emit(CallControlCallVO call, String type, String detail) {
        CallControlEventVO event = new CallControlEventVO();
        event.setId(eventSequence.incrementAndGet());
        event.setCallId(call.getCallId());
        event.setType(type);
        event.setStatus(call.getStatus());
        event.setSeatId(call.getSeatId());
        event.setAgentChannel(call.getAgentChannel());
        event.setTarget(call.getTarget());
        event.setTargetChannel(call.getTargetChannel());
        event.setLinkedId(call.getLinkedId());
        event.setDetail(detail);
        event.setTenantCode(call.getTenantCode());
        event.setTimestamp(now());
        synchronized (events) {
            events.addLast(event);
            while (events.size() > MAX_EVENTS) {
                events.removeFirst();
            }
        }
        broadcast(event);
        // 落库放最后：SSE 推给慢客户端不拖慢通话记录，记录异常也不会影响呼叫
        recordRecorder.onEvent(call);
    }

    private void broadcast(CallControlEventVO event) {
        log.debug("[CallControl] SSE 广播 type={}, clients={}", event.getType(), sseClients.size());
        if (sseClients.isEmpty()) {
            return;
        }
        String data;
        try {
            data = objectMapper.writeValueAsString(event);
        } catch (Exception exception) {
            log.warn("[CallControl] SSE 事件序列化失败, type={}: {}", event.getType(), exception.getMessage());
            return;
        }
        for (SseClient client : sseClients) {
            // 租户隔离：只推给同租户连接；无租户信息的事件（按 channel 挂断的临时会话）不广播，避免跨租户泄露通道名
            if (!Objects.equals(client.tenantCode, event.getTenantCode())) {
                continue;
            }
            client.send("call", event.getId(), data);
        }
    }

    /**
     * 判断两条通道是否是同一个 Local 通道的两半（Local/xxx;1 与 Local/xxx;2）。
     */
    private String localBase(String channel) {
        if (Fc.isBlank(channel) || !channel.startsWith("Local/")) {
            return null;
        }
        return channel.replaceFirst(";\\d$", "");
    }

    private void rememberThirdClosing(CallControlCallVO call) {
        long now = System.currentTimeMillis();
        closingThirdCalls.put(call.getCallId(), now);
        closingThirdCalls.entrySet().removeIf(item -> now - item.getValue() > THIRD_CLOSING_TTL_MS);
    }

    /**
     * 主动回收第三方后，Local 的 ;1/;2 和它拉起的 PJSIP 腿会各来一条 Hangup。
     * 标记在 TTL 内保留；客户腿和坐席腿挂断仍按真实挂机处理。
     */
    private boolean isClosingThird(String channel, CallControlCallVO call) {
        if (Fc.isBlank(channel)) {
            return false;
        }
        Long at = closingThirdCalls.get(call.getCallId());
        if (at == null) {
            return false;
        }
        if (System.currentTimeMillis() - at > THIRD_CLOSING_TTL_MS) {
            closingThirdCalls.remove(call.getCallId());
            return false;
        }
        return !channel.equals(call.getAgentChannel()) && !channel.equals(call.getTargetChannel());
    }

    /**
     * 判断 DialEnd 的通道是不是咨询/会议的第三方腿。
     * 第三方可能是 Local/...;1 或 ;2，也可能是它拉起的 PJSIP 腿；
     * 不能只做字符串相等，否则异步 Originate 回填 thirdChannel 之前的事件会漏掉。
     */
    private boolean isThirdLegChannel(String channel, CallControlCallVO call) {
        if (Fc.isBlank(channel)) {
            return false;
        }
        if (channel.equals(call.getThirdChannel()) || sameLocalPair(channel, call.getThirdChannel())) {
            return true;
        }
        if (!STATUS_CONSULTING.equals(call.getStatus()) && !STATUS_CONFERENCE.equals(call.getStatus())) {
            return false;
        }
        return !channel.equals(call.getAgentChannel()) && !channel.equals(call.getTargetChannel());
    }

    private boolean sameLocalPair(String left, String right) {
        String leftBase = localBase(left);
        String rightBase = localBase(right);
        return leftBase != null && leftBase.equals(rightBase);
    }

    private CallControlCallVO copy(CallControlCallVO source) {
        synchronized (source) {
            CallControlCallVO target = new CallControlCallVO();
            target.setCallId(source.getCallId());
            target.setSeatId(source.getSeatId());
            target.setSeatNo(source.getSeatNo());
            target.setSeatName(source.getSeatName());
            target.setExtension(source.getExtension());
            target.setAgentEndpoint(source.getAgentEndpoint());
            target.setDevice(source.getDevice());
            target.setAgentChannel(source.getAgentChannel());
            target.setTarget(source.getTarget());
            target.setTargetChannel(source.getTargetChannel());
            target.setLinkedId(source.getLinkedId());
            target.setStatus(source.getStatus());
            target.setDetail(source.getDetail());
            target.setHeld(source.getHeld());
            target.setHeldAt(source.getHeldAt());
            target.setMonitorMode(source.getMonitorMode());
            target.setThirdTarget(source.getThirdTarget());
            target.setThirdChannel(source.getThirdChannel());
            target.setThirdJoined(source.getThirdJoined());
            target.setRoom(source.getRoom());
            target.setConsultDetail(source.getConsultDetail());
            target.setCreatedAt(source.getCreatedAt());
            target.setAnsweredAt(source.getAnsweredAt());
            target.setEndedAt(source.getEndedAt());
            return target;
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
    }
}
