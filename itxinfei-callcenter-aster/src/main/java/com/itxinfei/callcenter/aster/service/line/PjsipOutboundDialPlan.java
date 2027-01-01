package com.itxinfei.callcenter.aster.service.line;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 默认 PJSIP 拨号串。
 * <p>
 * 机器人外呼默认走 {@code Local/} 包一层：通道名里带上号码记录ID、应答超时、端点与号码，
 * dialplan 据此做 {@code Dial} 并用 {@code DIALSTATUS} 以正确的 Q.850 原因挂断，
 * 后台才拿得到「忙/无应答/空号/拒接」这些结果码。
 * <p>
 * 关掉 {@code callcenter.asterisk.robot-local-dial} 即回落到改造前完全一致的
 * {@code PJSIP/<号码>@<端点>}，用于还没升级拨号计划的 Asterisk。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class PjsipOutboundDialPlan implements OutboundDialPlan {

    /** Asterisk 里承载「先 Dial 再用 DIALSTATUS 挂断」的 context。 */
    private static final String DEFAULT_ROBOT_CONTEXT = "outbound-robot-dial";

    private final boolean robotLocalDial;
    private final String robotContext;

    @Autowired
    public PjsipOutboundDialPlan(
            @Value("${callcenter.asterisk.robot-local-dial:true}") boolean robotLocalDial,
            @Value("${callcenter.asterisk.robot-dial-context:" + DEFAULT_ROBOT_CONTEXT + "}") String robotContext) {
        this.robotLocalDial = robotLocalDial;
        this.robotContext = robotContext;
    }

    /** 单测/手写代码用的默认实例：开启 Local 拨号腿，context 取默认名。 */
    public PjsipOutboundDialPlan() {
        this(true, DEFAULT_ROBOT_CONTEXT);
    }

    @Override
    public String buildChannel(String endpointId, String dialPhone) {
        return "PJSIP/" + dialPhone + "@" + endpointId;
    }

    /**
     * 生成的通道形如 {@code Local/dial-<callId>-<waitSeconds>-<端点>-<号码>@outbound-robot-dial}。
     * <p>
     * 各字段用 {@code -} 分隔而不是靠通道变量传递：Local 通道的另一条腿不保证继承 Originate 变量，
     * 写进扩展名里 dialplan 直接 CUT 解析，最稳。端点名（{@code trunk_1}）与纯数字号码都不含 {@code -}。
     */
    @Override
    public String buildRobotChannel(Long callId, String endpointId, String dialPhone, int waitSeconds) {
        if (!robotLocalDial) {
            return buildChannel(endpointId, dialPhone);
        }
        return "Local/dial-" + callId + "-" + Math.max(1, waitSeconds) + "-" + endpointId + "-" + dialPhone
                + "@" + robotContext;
    }
}
