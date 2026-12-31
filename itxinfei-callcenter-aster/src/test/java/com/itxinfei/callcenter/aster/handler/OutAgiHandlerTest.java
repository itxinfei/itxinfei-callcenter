package com.itxinfei.callcenter.aster.handler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 外呼目标号解析：AMI Originate 建出来的坐席腿，dialplan 会把坐席端点号当分机号传下来，
 * 采信它会把被叫写成坐席自己的分机号（实测落库 phone=3001），这里把判定钉住。
 */
class OutAgiHandlerTest {

    /** 话机拨号：extension 就是客户号码，直接采信 */
    @Test
    void usesDialedNumberForNormalAgentDial() {
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget("PJSIP/3001-00000001", "13900000001", "13900000001"));
    }

    /** AMI Originate：extension 是坐席自己端点号，改用 DNID（客户号码） */
    @Test
    void fallsBackToDnisWhenExtensionIsSelfEndpoint() {
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget("PJSIP/3001-00000001", "3001", "13900000001"));
    }

    /** 网页端坐席端点名带 web 后缀，两种写法都要认，否则漏判成客户号码 */
    @Test
    void recognizesWebEndpointBothWithAndWithoutSuffix() {
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget("PJSIP/3001web-00000001", "3001web", "13900000001"));
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget("PJSIP/3001web-00000001", "3001", "13900000001"));
    }

    /** extension 缺失：只能退回 DNID */
    @Test
    void fallsBackToDnisWhenExtensionMissing() {
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget("PJSIP/3001-00000001", null, "13900000001"));
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget("PJSIP/3001-00000001", "   ", "13900000001"));
    }

    /** 取不到通道名时不误判，仍按 extension 走 */
    @Test
    void keepsDialedNumberWhenChannelNameUnparsable() {
        assertEquals("13900000001",
                OutAgiHandler.outboundTarget(null, "13900000001", "13900000001"));
    }
}
