package com.itxinfei.callcenter.aster.realtime;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.itxinfei.callcenter.aster.pojo.vo.monitor.RealtimeMonitorVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.callcenter.aster.service.ICallSeatService;
import com.itxinfei.callcenter.aster.service.impl.CallMonitorServiceImpl;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 多实例监控聚合与跨实例挂断转发（对端用 JDK 内置 HttpServer 模拟）
 */
class CallMonitorMultiInstanceTest {

    private HttpServer server;
    private String baseUrl;
    private AtomicReference<String> hangupQuery = new AtomicReference<>();

    private ICallSeatService callSeatService;
    private RealtimeSessionRegistry sessionRegistry;
    private RealtimeSessionDirectory directory;
    private CallMonitorServiceImpl service;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/monitor/realtime", exchange -> {
            RealtimeMonitorVO remote = new RealtimeMonitorVO();
            RealtimeMonitorVO.SessionRow row = new RealtimeMonitorVO.SessionRow();
            row.setChannel("PJSIP/remote-9527");
            row.setDurationSeconds(7L);
            remote.setSessions(List.of(row));
            respond(exchange, "{\"status\":true,\"data\":" + JsonMapper.builder().build().writeValueAsString(remote) + "}");
        });
        server.createContext("/monitor/session/hangup", exchange -> {
            hangupQuery.set(exchange.getRequestURI().getRawQuery());
            respond(exchange, "{\"status\":true,\"data\":true}");
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        callSeatService = mock(ICallSeatService.class);
        when(callSeatService.board()).thenReturn(new SeatWorkbenchVO());
        sessionRegistry = mock(RealtimeSessionRegistry.class);
        directory = mock(RealtimeSessionDirectory.class);
        when(directory.remoteInstances()).thenReturn(List.of(new RealtimeSessionDirectory.InstanceRef("peer:9999", baseUrl)));
        when(directory.ownerOf(any())).thenAnswer(inv ->
                new RealtimeSessionDirectory.InstanceRef("peer:9999", baseUrl));
        service = new CallMonitorServiceImpl(callSeatService, sessionRegistry, directory, JsonMapper.builder().build());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void realtimeAggregatesRemoteInstanceSessions() {
        RealtimeMonitorVO vo = service.realtime(false);

        assertEquals(1, vo.getSessionCount());
        assertEquals("PJSIP/remote-9527", vo.getSessions().get(0).getChannel());
        assertEquals(7L, vo.getSessions().get(0).getDurationSeconds());
    }

    @Test
    void internalRequestDoesNotAggregate() {
        RealtimeMonitorVO vo = service.realtime(true);
        assertEquals(0, vo.getSessionCount());
    }

    @Test
    void hangupForwardsToOwnerWhenLocalMissing() {
        assertTrue(service.hangupSession("PJSIP/remote-9527"));
        assertEquals("channel=PJSIP%2Fremote-9527", hangupQuery.get());
    }

    @Test
    void localSessionHangupWinsWithoutForwarding() {
        RealtimeCallSession local = mock(RealtimeCallSession.class);
        when(local.isOver()).thenReturn(false);
        when(sessionRegistry.get("PJSIP/local-1")).thenReturn(local);

        assertTrue(service.hangupSession("PJSIP/local-1"));
        verify(local).forceHangup();
        assertNull(hangupQuery.get());
    }

    @Test
    void unknownChannelReturnsFalse() {
        when(directory.ownerOf("PJSIP/ghost")).thenReturn(null);
        assertFalse(service.hangupSession("PJSIP/ghost"));
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
