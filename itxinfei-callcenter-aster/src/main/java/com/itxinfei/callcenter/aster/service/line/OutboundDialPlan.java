package com.itxinfei.callcenter.aster.service.line;

/**
 * 外呼通道拨号串生成器。
 * <p>
 * 现有链路默认是 {@code PJSIP/<号码>@<端点>}。把这一行抽成 SPI，是为了以后接非 PJSIP
 * 供应商时只换实现，不动外呼调度、任务状态回写和 CDR。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface OutboundDialPlan {

    /**
     * 生成 Asterisk Originate 的 channel。
     *
     * @param endpointId 线路端点ID，例如 {@code trunk_1}
     * @param dialPhone  已经补齐前缀/补零后的被叫号码
     */
    String buildChannel(String endpointId, String dialPhone);

    /**
     * 机器人外呼使用的被叫腿 channel。
     * <p>
     * 直接用 {@code PJSIP/<号码>@<端点>} 发起时，被叫忙/空号/无应答在 Asterisk 里根本不会建通道，
     * Originate 只回一个笼统的失败（Uniqueid 为 unknown、Reason 为 0），后台拿不到 486/404 的区别，
     * 只能把号码还原成「未拨打」再重拨，结果码永远是空、次数也不涨，任务会无限重拨同一个号。
     * <p>
     * 把被叫腿包进一个 {@code Local/} 通道后，由 dialplan 里的 {@code Dial} 执行真正的落线，
     * 失败时用 {@code DIALSTATUS} 换算成 Q.850 原因挂断，挂机事件就能带上忙/无应答/空号语义。
     * <p>
     * 默认实现回落 {@link #buildChannel}（不改变行为）；需要区分结果码的部署换成 Local 版本，
     * 并保证 Asterisk 侧存在对应 context（见 scripts/deploy/asterisk/image/conf/extensions.conf）。
     *
     * @param callId      号码记录ID，写进通道名以便挂机事件反查
     * @param endpointId  线路端点ID
     * @param dialPhone   补前缀后的被叫号码
     * @param waitSeconds 应答超时秒数，超过按无应答处理
     */
    default String buildRobotChannel(Long callId, String endpointId, String dialPhone, int waitSeconds) {
        return buildChannel(endpointId, dialPhone);
    }
}
