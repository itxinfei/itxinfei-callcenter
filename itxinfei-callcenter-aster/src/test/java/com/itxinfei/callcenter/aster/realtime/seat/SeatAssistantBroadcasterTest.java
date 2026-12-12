package com.itxinfei.callcenter.aster.realtime.seat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.redisson.api.RTopic;
import org.redisson.api.RedissonClient;
import org.redisson.api.listener.MessageListener;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * 坐席助手事件管道单测：发布序列化、订阅投递不抛错
 */
class SeatAssistantBroadcasterTest {

    private RedissonClient redissonClient;
    @SuppressWarnings("unchecked")
    private RTopic topic = mock(RTopic.class);
    private SeatAssistantBroadcaster broadcaster;

    @BeforeEach
    void setUp() {
        redissonClient = mock(RedissonClient.class);
        doReturn(topic).when(redissonClient).getTopic(SeatAssistantBroadcaster.TOPIC);
        broadcaster = new SeatAssistantBroadcaster(redissonClient, JsonMapper.builder().build());
        broadcaster.subscribe();
    }

    @Test
    void publishSerializesEventJson() throws Exception {
        SeatAssistantEvent event = new SeatAssistantEvent()
                .setType(SeatAssistantEvent.Type.USER_TEXT)
                .setLinkedId("17600000000.123")
                .setChannel("PJSIP/100-abc")
                .setText("你好");

        broadcaster.publish(event);

        // publish(Object)，用捕获器取出实际 JSON 断言内容
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(topic).publish(captor.capture());
        String json = String.valueOf(captor.getValue());
        assertTrue(json.contains("\"type\":\"USER_TEXT\""));
        assertTrue(json.contains("\"linkedId\":\"17600000000.123\""));
        assertTrue(json.contains("\"text\":\"你好\""));
    }

    @Test
    void publishSkipsBlankLinkedId() {
        broadcaster.publish(new SeatAssistantEvent().setType(SeatAssistantEvent.Type.ALERT));
        verify(topic, never()).publish(anyString());
    }

    @SuppressWarnings("unchecked")
    @Test
    void deliveredEventIsSafeWithoutClients() throws Exception {
        // 捕获订阅监听器，模拟 Redis 回投一条事件；本机无 SSE 客户端时应安静丢弃
        ArgumentCaptor<MessageListener<String>> captor = ArgumentCaptor.forClass(MessageListener.class);
        verify(topic).addListener(eq(String.class), captor.capture());

        SeatAssistantEvent event = new SeatAssistantEvent()
                .setType(SeatAssistantEvent.Type.TURN_DONE)
                .setLinkedId("17600000000.123")
                .setInterrupted(true);
        String json = JsonMapper.builder().build().writeValueAsString(event);
        assertDoesNotThrow(() -> captor.getValue().onMessage(SeatAssistantBroadcaster.TOPIC, json));
    }
}
