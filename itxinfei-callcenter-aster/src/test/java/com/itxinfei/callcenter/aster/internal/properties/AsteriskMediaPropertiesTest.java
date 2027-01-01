package com.itxinfei.callcenter.aster.internal.properties;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 媒体流端口口径：监听端口必须等于基端口 + 偏移量，且向 Asterisk 声明的地址用同一个端口。
 * <p>同机多实例部署时靠 portOffset 错开（OPT-33）；偏移为 0 时与历史行为完全一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class AsteriskMediaPropertiesTest {

    @Test
    void listenPortIsBasePlusOffset() {
        AsteriskMediaProperties properties = new AsteriskMediaProperties();
        AsteriskMediaProperties.Stream stream = properties.getStream();
        stream.setPort(18091);
        stream.setPortOffset(0);
        assertEquals(18091, stream.getListenPort());

        stream.setPortOffset(100);
        assertEquals(18191, stream.getListenPort());
    }

    @Test
    void declaredAddressUsesListenPort() {
        AsteriskMediaProperties properties = new AsteriskMediaProperties();
        AsteriskMediaProperties.Stream stream = properties.getStream();
        stream.setHost("192.168.20.180");
        stream.setPort(18091);
        stream.setPortOffset(100);
        // Asterisk 按这个地址回连，端口必须是实际监听口，否则媒体流连不进来
        assertEquals("192.168.20.180:18191", properties.getStreamAddress());
    }
}
