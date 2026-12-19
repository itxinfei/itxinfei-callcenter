package com.itxinfei.callcenter.aster.service.line;

/**
 * 外呼通道拨号串生成器。
 * <p>
 * 现有链路默认是 {@code PJSIP/<号码>@<端点>}。把这一行抽成 SPI，是为了以后接非 PJSIP
 * 供应商时只换实现，不动外呼调度、任务状态回写和 CDR。当前唯一实现保持原输出不变。
 *
 * @author itxinfei
 */
public interface OutboundDialPlan {

    /**
     * 生成 Asterisk Originate 的 channel。
     *
     * @param endpointId 线路端点ID，例如 {@code trunk_1}
     * @param dialPhone  已经补齐前缀/补零后的被叫号码
     */
    String buildChannel(String endpointId, String dialPhone);
}
