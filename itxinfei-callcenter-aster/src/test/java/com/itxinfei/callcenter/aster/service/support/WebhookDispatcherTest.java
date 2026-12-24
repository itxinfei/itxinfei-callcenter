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
import java.net.InetAddress;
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
        dispatcher = new WebhookDispatcher(webhookDao, webhookLogDao, JsonMapper.builder().build(), 2, 2, 100, false);
        // 接收端跑在本机 127.0.0.1，仅单测放行回环；生产默认严格拒回环
        WebhookUrlValidator validator = new WebhookUrlValidator();
        validator.setAllowLoopback(true);
        dispatcher.setUrlValidator(validator);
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

    @Test
    void testDeliveryRejectsSsrfTargets() {
        // 严格校验器（生产默认）：回环、私网、云元数据、非 http/https 全部拒，且不发出请求
        WebhookDispatcher strict = new WebhookDispatcher(
                webhookDao, webhookLogDao, JsonMapper.builder().build(), 2, 2, 100, false);
        List<String> blocked = List.of(
                "http://127.0.0.1/hook",
                "http://169.254.169.254/latest/meta-data/",
                "http://10.0.0.5/x",
                "http://172.16.1.1/x",
                "http://192.168.1.1/x",
                "http://[::1]/x",
                "ftp://example.com/x");
        for (String url : blocked) {
            WebhookDispatcher.DeliveryOutcome outcome = strict.testDelivery(url, null, "test");
            assertTrue(!outcome.success(), url + " 应被 SSRF 校验拒绝");
            assertTrue(outcome.message() != null && outcome.message().startsWith("blocked:"),
                    url + " 拒绝原因应以 blocked: 开头，实际：" + outcome.message());
        }
        String reason = strict.checkUrl("http://10.0.0.5/x");
        assertTrue(reason != null && reason.contains("拒绝"), "保存期校验应返回拒绝原因");
        // 公网 IP 字面量不依赖 DNS 解析，校验应放行（返回 null）
        assertEquals(null, strict.checkUrl("http://93.184.216.34/x"));
    }

    @Test
    void testDeliveryRejectsHttpWhenHttpsRequired() {
        // 生产开关：require-https=true 时即便接收端在回环也必须走加密链路
        WebhookDispatcher secure = new WebhookDispatcher(
                webhookDao, webhookLogDao, JsonMapper.builder().build(), 2, 2, 100, true);
        WebhookUrlValidator validator = new WebhookUrlValidator();
        validator.setAllowLoopback(true);
        secure.setUrlValidator(validator);

        WebhookDispatcher.DeliveryOutcome outcome = secure.testDelivery(baseUrl, null, "test");
        assertTrue(!outcome.success(), "http 地址在 require-https=true 下应被拒");
        assertTrue(outcome.message() != null && outcome.message().contains("https"),
                "拒绝原因应提示必须使用 https，实际：" + outcome.message());
        assertEquals(null, receivedBody.get(), "被拒时不应发出任何请求");
    }

    @Test
    void postUsesVerifiedAddressSnapshotInsteadOfSystemDns() throws Exception {
        // DNS 重绑定封堵的核心回归：URL 主机名 example.invalid 本身不可解析，
        // 只有校验时冻结的 127.0.0.1 快照能把请求送到本地接收端。
        // 一旦连接层回落到系统 DNS（重绑定窗口重新打开），这次投递必然失败。
        WebhookUrlValidator validator = mock(WebhookUrlValidator.class);
        when(validator.rejectReason(any())).thenReturn(null);
        when(validator.resolveVerified(any())).thenReturn(new WebhookUrlValidator.ResolvedUrl(
                "example.invalid", new InetAddress[]{InetAddress.getByName("127.0.0.1")}));
        dispatcher.setUrlValidator(validator);

        String url = "http://example.invalid:" + server.getAddress().getPort() + "/hook";
        WebhookDispatcher.DeliveryOutcome outcome = dispatcher.testDelivery(url, SECRET, "queue.join");

        assertTrue(outcome.success(), "应使用校验快照里的 127.0.0.1 建连，实际：" + outcome.message());
        assertEquals(200, outcome.statusCode());
        assertEquals("sha256=" + hmac(receivedBody.get(), SECRET), receivedSignature.get(),
                "走快照地址投递同样要带签名");
    }

    @Test
    void connectionRefusesSnapshotOfAnotherHost() throws Exception {
        // 快照主机名与 URL 实际主机名不一致时，连接层必须拒绝解析而不是硬用快照：
        // 否则校验结果和真实目标脱钩，重绑定防护形同虚设
        WebhookUrlValidator validator = mock(WebhookUrlValidator.class);
        when(validator.rejectReason(any())).thenReturn(null);
        when(validator.resolveVerified(any())).thenReturn(new WebhookUrlValidator.ResolvedUrl(
                "unrelated.invalid", new InetAddress[]{InetAddress.getByName("127.0.0.1")}));
        dispatcher.setUrlValidator(validator);

        WebhookDispatcher.DeliveryOutcome outcome = dispatcher.testDelivery(baseUrl, null, "test");

        assertTrue(!outcome.success(), "校验快照与目标主机名不一致时应建连失败，实际：" + outcome.message());
        assertEquals(null, receivedBody.get(), "不得把请求发到快照地址");
    }

    @Test
    void postFailsClosedWhenNoVerifiedSnapshot() {
        // resolveVerified 返回 null（校验未通过）时直接 blocked，连都不连——绝不能因缺快照而放行
        WebhookUrlValidator validator = mock(WebhookUrlValidator.class);
        when(validator.rejectReason(any())).thenReturn(null);
        when(validator.resolveVerified(any())).thenReturn(null);
        dispatcher.setUrlValidator(validator);

        WebhookDispatcher.DeliveryOutcome outcome = dispatcher.testDelivery(baseUrl, null, "test");

        assertTrue(!outcome.success(), "没有校验快照时必须失败");
        assertTrue(outcome.message() != null && outcome.message().startsWith("blocked:"),
                "应以 blocked: 开头，实际：" + outcome.message());
        assertEquals(null, receivedBody.get(), "fail-closed 时不应发出任何请求");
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
