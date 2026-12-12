package com.itxinfei.callcenter.aster.realtime;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskInstanceProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RMapCache;
import org.redisson.api.RedissonClient;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 多实例会话目录单测：通道归属登记/查询/心跳续期/对端枚举
 */
class RealtimeSessionDirectoryTest {

    private RedissonClient redissonClient;
    @SuppressWarnings("unchecked")
    private RMapCache<String, String> sessions = mock(RMapCache.class);
    @SuppressWarnings("unchecked")
    private RMapCache<String, String> instances = mock(RMapCache.class);
    private RealtimeSessionRegistry sessionRegistry;
    private RealtimeSessionDirectory directory;

    @BeforeEach
    void setUp() {
        redissonClient = mock(RedissonClient.class);
        // getMapCache 为泛型方法，用 doReturn 规避 thenReturn 的类型推断限制
        doReturn(sessions).when(redissonClient).getMapCache("itxinfei-callcenter:realtime:sessions");
        doReturn(instances).when(redissonClient).getMapCache("itxinfei-callcenter:realtime:instances");
        sessionRegistry = new RealtimeSessionRegistry();

        AsteriskInstanceProperties properties = new AsteriskInstanceProperties();
        properties.setInstanceId("host-a:9999");
        properties.setBaseUrl("http://10.0.0.1:9999/");
        directory = new RealtimeSessionDirectory(redissonClient, sessionRegistry, properties,
                JsonMapper.builder().build());
        ReflectionTestUtils.setField(directory, "serverPort", 9999);
        directory.init();
    }

    @Test
    void registerWritesOwnerJsonAndRenewsInstanceEntry() throws Exception {
        directory.register("PJSIP/100-abc");

        verify(sessions).put(eq("PJSIP/100-abc"), contains("\"instanceId\":\"host-a:9999\""),
                eq(30L), eq(TimeUnit.SECONDS));
        verify(instances).put(eq("host-a:9999"), eq("http://10.0.0.1:9999"),
                eq(30L), eq(TimeUnit.SECONDS));
    }

    @Test
    void ownerOfParsesRefAndReturnsNullWhenAbsent() throws Exception {
        when(sessions.get("PJSIP/100-abc"))
                .thenReturn("{\"instanceId\":\"host-b:9999\",\"baseUrl\":\"http://10.0.0.2:9999\"}");

        RealtimeSessionDirectory.InstanceRef ref = directory.ownerOf("PJSIP/100-abc");
        assertNotNull(ref);
        assertEquals("host-b:9999", ref.getInstanceId());
        assertFalse(directory.isLocal(ref));

        assertNull(directory.ownerOf("PJSIP/none"));
        assertNull(directory.ownerOf(" "));
    }

    @Test
    void unregisterRemovesChannelEntry() {
        directory.unregister("PJSIP/100-abc");
        verify(sessions).remove("PJSIP/100-abc");
    }

    @Test
    void remoteInstancesExcludesSelfAndDeduplicatesByBaseUrl() {
        Map<String, String> all = new LinkedHashMap<>();
        all.put("host-a:9999", "http://10.0.0.1:9999");
        all.put("host-b:9999", "http://10.0.0.2:9999");
        all.put("host-c:9999", "http://10.0.0.2:9999");
        when(instances.readAllMap()).thenReturn(all);

        var remotes = directory.remoteInstances();
        assertEquals(1, remotes.size());
        assertEquals("host-b:9999", remotes.get(0).getInstanceId());
    }

    @Test
    void heartbeatRewritesLiveSessionsFromRegistry() {
        RealtimeCallSession session = mock(RealtimeCallSession.class);
        when(session.getChannelName()).thenReturn("PJSIP/100-xyz");
        sessionRegistry.register(session);

        directory.heartbeat();

        verify(sessions).put(eq("PJSIP/100-xyz"), anyString(), anyLong(), any(TimeUnit.class));
        verify(instances).put(eq("host-a:9999"), anyString(), anyLong(), any(TimeUnit.class));
    }
}
