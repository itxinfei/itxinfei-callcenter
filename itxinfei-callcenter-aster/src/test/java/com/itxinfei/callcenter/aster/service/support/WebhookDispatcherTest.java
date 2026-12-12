package com.itxinfei.callcenter.aster.service.support;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.WebhookDao;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.WebhookLogDao;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookLogDO;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Webhook 投递器实测：本地起一个真 HTTP 接收端，验证 HMAC 签名、异步投递与结果回写。
 *
 * <p>不打桩 HTTP 层——签名算错、头缺失、异步丢结果这类问题只有真发一次请求才会暴露。</p>
 */
class WebhookDispatcherTest {

    private static final String SECRET = "s3cret";
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedEvent = new AtomicReference<>();
    private final AtomicReference<String> receivedSignature = new AtomicReference<>();

    private WebhookDao webhookDao;
    private WebhookLogDao webhookLogDao;
    private WebhookDispatcher dispatcher;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", this::handle);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/hook";

        webhookDao = mock(WebhookDao.class);
        webhookLogDao = mock(WebhookLogDao.class);
        dispatcher = new WebhookDispatcher(webhookDao, webhookLogDao, JsonMapper.builder().build());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void testDeliveryPostsSignedJson() {
        WebhookDispatcher.DeliveryOutcome outcome =
                dispatcher.testDelivery(baseUrl, SECRET, "queue.join");

        assertTrue(outcome.success(), "本地接收端应返回 2xx");
        assertEquals(200, outcome.statusCode());
        assertTrue(outcome.costMs() >= 0);

        assertNotNull(receivedBody.get(), "接收端应收到报文");
        assertEquals("queue.join", receivedEvent.get());
        String expected = "sha256=" + hmac(receivedBody.get(), SECRET);
        assertEquals(expected, receivedSignature.get(), "X-ITXINFEI-Signature 必须是 body 的 HmacSHA256");
        assertTrue(receivedBody.get().contains("\"event\":\"queue.join\""));
    }

    @Test
    void submitDeliversAsyncAndWritesBackResult() {
        WebhookDO subscriber = new WebhookDO()
                .setId(7L)
                .setName("测试订阅")
                .setUrl(baseUrl)
                .setSecret(SECRET)
                .setEnabled(1);
        when(webhookDao.listEnabled("queue.join")).thenReturn(List.of(subscriber));
        doAnswer(invocation -> {
            ((WebhookLogDO) invocation.getArgument(0)).setId(1L);
            return Boolean.TRUE;
        }).when(webhookLogDao).save(any(WebhookLogDO.class));

        assertDoesNotThrow(() -> dispatcher.submit("queue.join", "000000",
                Map.of("callId", "1701234567.0001")));

        verify(webhookLogDao, timeout(5000)).updateById(any(WebhookLogDO.class));
        ArgumentCaptor<WebhookLogDO> captor = ArgumentCaptor.forClass(WebhookLogDO.class);
        verify(webhookLogDao).updateById(captor.capture());
        WebhookLogDO finished = captor.getValue();
        assertEquals(Boolean.TRUE, finished.getSuccess(), "投递成功后应回写 success=true");
        assertEquals(200, finished.getStatusCode());
        assertTrue(finished.getCostMs() >= 0);
        assertEquals("sha256=" + hmac(receivedBody.get(), SECRET), receivedSignature.get(),
                "事件报文同样要带签名");
        assertTrue(!receivedBody.get().contains("\n") && !receivedBody.get().contains("\r"),
                "webhook 报文应是紧凑单行 JSON，不能被全局 INDENT_OUTPUT 撑成多行");
    }

    private void handle(HttpExchange exchange) throws java.io.IOException {
        receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        receivedEvent.set(exchange.getRequestHeaders().getFirst("X-ITXINFEI-Event"));
        receivedSignature.set(exchange.getRequestHeaders().getFirst("X-ITXINFEI-Signature"));
        byte[] response = "ok".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }

    private String hmac(String body, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
