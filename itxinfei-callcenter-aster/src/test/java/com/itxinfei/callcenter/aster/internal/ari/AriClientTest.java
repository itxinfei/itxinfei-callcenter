package com.itxinfei.callcenter.aster.internal.ari;

import com.itxinfei.callcenter.aster.internal.properties.AsteriskAmiProperties;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAriProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ARI 客户端：URL/方法/认证正确，非 2xx 抛错；host 留空时回落 AMI 同机。
 */
class AriClientTest {

    private HttpServer server;
    private AriClient client;
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ari/", exchange -> {
            lastMethod.set(exchange.getRequestMethod());
            lastPath.set(exchange.getRequestURI().toString());
            lastAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        AsteriskAriProperties ari = new AsteriskAriProperties();
        ari.setHost("127.0.0.1");
        ari.setPort(server.getAddress().getPort());
        ari.setUsername("itxinfei-callcenter");
        ari.setPassword("itxinfei-callcenter");
        AsteriskAmiProperties ami = new AsteriskAmiProperties();
        ami.setHost("192.168.20.88");
        ami.setPort(5038);
        client = new AriClient(ari, ami);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void startMohPostsToChannelMohWithBasicAuth() {
        client.startMoh("PJSIP/1000-00000001");

        assertEquals("POST", lastMethod.get());
        assertEquals("/ari/channels/PJSIP/1000-00000001/moh", lastPath.get());
        assertEquals(authorizationHeader(), lastAuth.get());
    }

    @Test
    void stopMohDeletesChannelMoh() {
        client.stopMoh("PJSIP/1000-00000001");

        assertEquals("DELETE", lastMethod.get());
        assertEquals("/ari/channels/PJSIP/1000-00000001/moh", lastPath.get());
    }

    @Test
    void mutePostsDirectionBoth() {
        client.mute("PJSIP/1000-00000001");

        assertEquals("POST", lastMethod.get());
        assertEquals("/ari/channels/PJSIP/1000-00000001/mute?direction=both", lastPath.get());
    }

    @Test
    void unmuteDeletesDirectionBoth() {
        client.unmute("PJSIP/1000-00000001");

        assertEquals("DELETE", lastMethod.get());
        assertEquals("/ari/channels/PJSIP/1000-00000001/mute?direction=both", lastPath.get());
    }

    @Test
    void non2xxRaisesWithStatusAndBody() {
        server.removeContext("/ari/");
        server.createContext("/ari/", exchange -> {
            byte[] body = "boom".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> client.startMoh("PJSIP/1000-00000001"));
        assertTrue(ex.getMessage().contains("http=500"), ex.getMessage());
        assertTrue(ex.getMessage().contains("boom"), ex.getMessage());
    }

    @Test
    void blankAriHostFallsBackToAmiHost() {
        AsteriskAriProperties ari = new AsteriskAriProperties();
        ari.setHost(" ");
        ari.setPort(server.getAddress().getPort());
        // ARI 密码已不再内置默认值，用例自行构造配置时必须显式给出
        ari.setUsername("itxinfei-callcenter");
        ari.setPassword("itxinfei-callcenter");
        AsteriskAmiProperties ami = new AsteriskAmiProperties();
        ami.setHost("127.0.0.1");
        AriClient fallback = new AriClient(ari, ami);

        // host 用 AMI 的地址，端口仍取 ARI 配置，请求能通即证明回落生效
        fallback.startMoh("PJSIP/1000-00000001");
        assertEquals("POST", lastMethod.get());
    }

    private static String authorizationHeader() {
        return "Basic " + Base64.getEncoder()
                .encodeToString("itxinfei-callcenter:itxinfei-callcenter".getBytes(StandardCharsets.UTF_8));
    }
}
