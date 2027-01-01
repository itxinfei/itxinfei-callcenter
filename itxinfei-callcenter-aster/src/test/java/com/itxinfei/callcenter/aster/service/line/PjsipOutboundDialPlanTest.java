package com.itxinfei.callcenter.aster.service.line;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 拨号串 SPI 的回归测试：默认实现必须和改造前完全一致。
 *
 * @author itxinfei（心飞为你飞）
 */
class PjsipOutboundDialPlanTest {

    @Test
    void defaultPlanKeepsOriginalPjsipChannel() {
        OutboundDialPlan plan = new PjsipOutboundDialPlan();

        assertEquals("PJSIP/13800138000@trunk_7", plan.buildChannel("trunk_7", "13800138000"));
        assertEquals("PJSIP/013800138000@trunk_7", plan.buildChannel("trunk_7", "013800138000"));
    }
}
