package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.OutTaskCallMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.event.HangupEvent;
import org.asteriskjava.manager.event.OriginateFailureEvent;
import org.asteriskjava.manager.event.OriginateResponseEvent;
import org.asteriskjava.manager.event.OriginateSuccessEvent;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiEvent;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiListener;
import com.itxinfei.callcenter.aster.internal.ami.listener.EventAbstractListener;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 外呼任务 AMI 事件回写。
 * <p>
 * 调度器只负责把呼叫交出去，真正的拨打结果在这里落库：
 * <ul>
 *   <li>{@link OriginateResponseEvent} 成功时记录 linkedId 并把拨打次数加一；</li>
 *   <li>失败时把号码还原到占用前的状态，下一轮可以继续取；</li>
 *   <li>{@link HangupEvent} 按 Asterisk 挂机原因写入拨打结果。</li>
 * </ul>
 * 这里直接走 Mapper 的显式 SQL，不依赖租户上下文，避免 AMI 线程没有租户信息时更新不到数据。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Order(40)
@Component
@AmiListener({OriginateResponseEvent.class, OriginateSuccessEvent.class, OriginateFailureEvent.class, HangupEvent.class})
@RequiredArgsConstructor
public class OutboundTaskCallListener extends EventAbstractListener {

    private static final String ACTION_ID_PREFIX = "itxinfei-callcenter-out-";

    /** 机器人外呼的被叫腿通道名前缀，见 PjsipOutboundDialPlan#buildRobotChannel。 */
    private static final String ROBOT_DIAL_PREFIX = "Local/dial-";

    private final OutTaskCallMapper outTaskCallMapper;

    @AmiEvent(OriginateResponseEvent.class)
    public void onOriginateResponse(OriginateResponseEvent event) {
        handleOriginate(event);
    }

    @AmiEvent(OriginateSuccessEvent.class)
    public void onOriginateSuccess(OriginateSuccessEvent event) {
        handleOriginate(event);
    }

    @AmiEvent(OriginateFailureEvent.class)
    public void onOriginateFailure(OriginateFailureEvent event) {
        handleOriginate(event);
    }

    @AmiEvent(HangupEvent.class)
    public void onHangup(HangupEvent event) {
        if (isRobotDialLegWithoutCause(event)) {
            // Local 发起腿（;1）的挂机原因恒为 0：Asterisk 不把被叫腿的 Q.850 原因继承给它。
            // 真实结局由 ;2 腿/中继腿的挂机事件给（实测接听=16、忙=17、空号=1），这里直接放过，
            // 否则接通的话会被这条 0 抢先写成 1002（未接听）。
            return;
        }
        onRobotDialLegHangup(event);
        Long callId = findPlayingCall(event.getLinkedId());
        if (callId == null) {
            // Originate 记录的通道唯一 ID 在部分桥接/转接场景下与 linkedId 不一致，补一次 uniqueId 匹配
            callId = findPlayingCall(event.getUniqueId());
        }
        if (callId == null) {
            return;
        }
        CallHangStateEnum result = CallHangStateEnum.getBySourceAsteriskCause(event.getCause());
        // AMD 已判机器应答时以 call_info 口径为准：电话接通了但没跟真人说上话，
        // 不能被 Asterisk 的“正常挂机”掩盖成 1000，否则重呼策略和接通率会拿到假触达
        Integer hangupState = outTaskCallMapper.selectHangupStateByLinkedId(event.getLinkedId());
        if (hangupState != null
                && hangupState.equals(CallHangStateEnum.MACHINE.getValue())
                && result != CallHangStateEnum.MACHINE) {
            result = CallHangStateEnum.MACHINE;
            log.warn("[OutboundScheduler] 外呼按机器应答回写, call={}, linkedId={}", callId, event.getLinkedId());
        }
        if (outTaskCallMapper.finishCall(callId, result.getValue()) > 0) {
            log.info("[OutboundScheduler] 外呼结束, call={}, linkedId={}, uniqueId={}, cause={}, result={}",
                    callId, event.getLinkedId(), event.getUniqueId(), event.getCause(), result.getName());
        }
    }

    private Long findPlayingCall(String channelId) {
        if (Fc.isBlank(channelId)) {
            return null;
        }
        return outTaskCallMapper.selectPlayingIdByLinkedId(channelId);
    }

    /**
     * 被叫在接通前就结束（忙/无应答/空号/拒接）时补写结果码。
     * <p>
     * 机器人外呼的被叫腿包了一层 {@code Local/dial-<callId>-...}，dialplan 用 {@code DIALSTATUS}
     * 换算成 Q.850 原因挂断，所以这里能拿到 17（忙）/18、19（无应答）/1（空号）/21（拒接）等语义。
     * <p>
     * 这类呼叫在 Asterisk 里没有建 PJSIP 通道，{@code linked_id} 始终为空，用不上「按 linkedId 找拨打中」，
     * 只能靠通道名里的号码记录ID直接回写；已接通并回写过的记录（有 linked_id 或已有结果）由 SQL 条件挡住，不会覆盖。
     */
    private void onRobotDialLegHangup(HangupEvent event) {
        Long callId = parseRobotDialCallId(event.getChannel());
        if (callId == null) {
            return;
        }
        if (event.getCause() == null || event.getCause() == 0) {
            // 0 = 原因不明，只出现在 Local 发起腿上，没有语义，不能当结果码用
            return;
        }
        CallHangStateEnum result = CallHangStateEnum.getBySourceAsteriskCause(event.getCause());
        if (outTaskCallMapper.finishDialFailed(callId, result.getValue()) > 0) {
            log.warn("[OutboundScheduler] 被叫未接通, 按挂机原因回写, call={}, channel={}, cause={}, result={}",
                    callId, event.getChannel(), event.getCause(), result.getName());
        }
    }

    /**
     * 是否为「挂机原因不可用」的机器人被叫腿挂机事件：只有 {@code Local/dial-...} 发起腿、原因 0/空 才算。
     */
    private boolean isRobotDialLegWithoutCause(HangupEvent event) {
        String channel = event.getChannel();
        if (Fc.isBlank(channel) || !channel.startsWith(ROBOT_DIAL_PREFIX)) {
            return false;
        }
        return event.getCause() == null || event.getCause() == 0;
    }

    /**
     * 从 {@code Local/dial-<callId>-<超时>-<端点>-<号码>@context;2} 里取号码记录ID。
     */
    private Long parseRobotDialCallId(String channel) {
        if (Fc.isBlank(channel)) {
            return null;
        }
        String name = channel;
        int semi = name.indexOf(';');
        if (semi > 0) {
            name = name.substring(0, semi);
        }
        if (!name.startsWith(ROBOT_DIAL_PREFIX)) {
            return null;
        }
        String body = name.substring(ROBOT_DIAL_PREFIX.length());
        int dash = body.indexOf('-');
        if (dash <= 0) {
            return null;
        }
        try {
            return Long.valueOf(body.substring(0, dash));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void handleOriginate(OriginateResponseEvent event) {
        String actionId = event.getActionId();
        if (actionId == null || !actionId.startsWith(ACTION_ID_PREFIX)) {
            return;
        }
        // 前缀自带连字符（itxinfei-callcenter-out-），整串 split 会得到 5 段而非 4 段，
        // 事件会被误判为「无法识别」直接丢弃，导致话单永远停在拨打中、失败也无法恢复。
        // 先剥前缀，再从右找分隔符，兼容 callId / previous 任意长度。
        String body = actionId.substring(ACTION_ID_PREFIX.length());
        int splitAt = body.lastIndexOf('-');
        if (splitAt <= 0 || splitAt == body.length() - 1) {
            log.warn("[OutboundScheduler] 无法识别的 Originate ActionID: {}", actionId);
            return;
        }
        Long callId;
        int previous;
        try {
            callId = Long.valueOf(body.substring(0, splitAt));
            previous = Integer.parseInt(body.substring(splitAt + 1));
        } catch (NumberFormatException exception) {
            log.warn("[OutboundScheduler] 无法解析 Originate ActionID: {}", actionId);
            return;
        }
        if (!event.isSuccess()) {
            // Local 通道 Originate 被叫未接通（忙/无应答/空号）时，Asterisk 同样回
            // OriginateResponse=Failure（实测 reason=0），而真实结局由 dialplan 换算 DIALSTATUS
            // 后经挂机事件落库。若那条链路已经写过结果，这里再回滚/报警既覆盖不了数据、
            // 又会在日志里冒充「线路发起失败」，掩盖真正的故障
            OutTaskCallDO current = outTaskCallMapper.selectOneById(callId);
            if (current != null && !Integer.valueOf(2).equals(current.getStatus())) {
                log.debug("[OutboundScheduler] Originate 结果与挂机回写重复，忽略, call={}, reason={}, status={}, result={}",
                        callId, event.getReason(), current.getStatus(), current.getCallResult());
                return;
            }
            outTaskCallMapper.restorePlaying(callId, previous);
            log.warn("[OutboundScheduler] Originate 发起失败（通道未建立）, call={}, reason={}, actionId={}",
                    callId, event.getReason(), actionId);
            return;
        }
        String uniqueId = event.getUniqueId();
        if (Fc.isBlank(uniqueId)) {
            // 没有通道唯一 ID 就无法在挂机时配对，宁可回滚状态让下一轮重试
            outTaskCallMapper.restorePlaying(callId, previous);
            log.warn("[OutboundScheduler] Originate 成功但缺少 UniqueId, 已回滚, call={}", callId);
            return;
        }
        if (outTaskCallMapper.markOriginated(callId, uniqueId, LocalDateTime.now(ZoneId.of("Asia/Shanghai"))) > 0) {
            log.info("[OutboundScheduler] Originate 成功, call={}, linkedId={}", callId, uniqueId);
        }
    }
}
