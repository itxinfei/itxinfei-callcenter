package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.core.util.StrUtil;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.WebhookDao;
import com.itxinfei.callcenter.aster.dbs.dao.webhook.WebhookLogDao;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookDO;
import com.itxinfei.callcenter.aster.dbs.entity.webhook.WebhookLogDO;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Webhook 投递器：把事件 POST 到业务系统，并留下投递记录。
 *
 * <p>三条硬约束：</p>
 * <ul>
 *     <li>异步执行，AMI/AGI 线程只负责入队，不被外网慢响应拖住；</li>
 *     <li>签名密钥只在服务端用，报文带 {@code X-ITXINFEI-Signature}，业务方按需校验；</li>
 *     <li>投递失败只记日志，不重试、不抛异常——重试由 {@code POST /webhook/retry/{logId}} 显式触发；</li>
 *     <li>出网走 Apache HttpClient 5，DNS 解析由 {@link #VERIFIED_DNS} 接管：只认校验时冻结的地址快照，
 *         从连接层封堵 DNS 重绑定（校验时公网、建连时内网）。</li>
 * </ul>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class WebhookDispatcher {

    private static final Timeout CONNECT_TIMEOUT = Timeout.ofSeconds(3);
    private static final Timeout RESPONSE_TIMEOUT = Timeout.ofSeconds(5);
    private static final int MAX_RESPONSE_CHARS = 1000;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final WebhookDao webhookDao;
    private final WebhookLogDao webhookLogDao;
    /** 全局 ObjectMapper 开了 INDENT_OUTPUT（HTTP 响应要美化），webhook 报文单独用紧凑副本，避免多行报文影响按行解析与业务方日志 */
    private final ObjectMapper webhookMapper;

    /** 生产强制 https：事件报文与 HMAC 签名不允许明文过网；替换校验器时也要沿用 */
    private final boolean requireHttps;

    public WebhookDispatcher(WebhookDao webhookDao, WebhookLogDao webhookLogDao, ObjectMapper objectMapper,
                             @Value("${itxinfei-callcenter.webhook.core-pool-size:2}") int corePoolSize,
                             @Value("${itxinfei-callcenter.webhook.max-pool-size:2}") int maxPoolSize,
                             @Value("${itxinfei-callcenter.webhook.queue-capacity:100}") int queueCapacity,
                             @Value("${itxinfei-callcenter.webhook.require-https:false}") boolean requireHttps) {
        this.webhookDao = webhookDao;
        this.webhookLogDao = webhookLogDao;
        // Jackson 3 的 ObjectMapper 不可变：rebuild() 拿 builder 关缩进后再 build() 出新实例
        this.webhookMapper = objectMapper.rebuild()
                .disable(SerializationFeature.INDENT_OUTPUT)
                .build();
        this.requireHttps = requireHttps;
        this.executor = newWebhookExecutor(corePoolSize, maxPoolSize, queueCapacity);
        if (!requireHttps) {
            log.warn("[Webhook] 未开启 itxinfei-callcenter.webhook.require-https，事件将以明文 http 推送；生产必须置 true");
        }
    }

    /** 当前线程正在投递的目标地址快照，{@link #post} 进入时放入、结束必清 */
    private static final ThreadLocal<WebhookUrlValidator.ResolvedUrl> VERIFIED_ADDRESS =
            new ThreadLocal<>();

    /**
     * 连接层专用 DNS 解析器：只返回「本次校验已冻结」的地址快照；没有对应快照就直接拒绝解析。
     * 绝不回落到系统解析——否则校验与建连用的是两次独立解析，DNS 重绑定窗口重新打开。
     */
    private static final DnsResolver VERIFIED_DNS = new DnsResolver() {
        @Override
        public InetAddress[] resolve(String host) throws UnknownHostException {
            WebhookUrlValidator.ResolvedUrl current = VERIFIED_ADDRESS.get();
            if (current != null && current.host().equals(host)) {
                return current.addresses();
            }
            // 没有对应快照就拒绝解析：绝不回落系统 DNS，否则重绑定窗口重新打开
            throw new UnknownHostException("拒绝未经验证的地址解析: " + host);
        }

        @Override
        public String resolveCanonicalHostname(String host) {
            return host;
        }
    };

    private final CloseableHttpClient httpClient = HttpClients.custom()
            .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                    .setDnsResolver(VERIFIED_DNS)
                    .build())
            .setDefaultRequestConfig(RequestConfig.custom()
                    .setConnectTimeout(CONNECT_TIMEOUT)
                    .setConnectionRequestTimeout(CONNECT_TIMEOUT)
                    .setResponseTimeout(RESPONSE_TIMEOUT)
                    .build())
            .build();

    /** 推送地址 SSRF 校验；默认严格（拒回环/私网/元数据），单测需要时可放宽回环 */
    private WebhookUrlValidator urlValidator = new WebhookUrlValidator();

    /** 仅测试用：本地接收端跑在 127.0.0.1，需要放行回环地址 */
    void setUrlValidator(WebhookUrlValidator urlValidator) {
        this.urlValidator = urlValidator;
        // 替换校验器后仍沿用启动时的 https 策略，否则测试里换一次就把生产开关弄丢
        this.urlValidator.setRequireHttps(requireHttps);
    }

    private final ExecutorService executor;

    /**
     * 队列满了丢最旧的待投递任务并告警，绝不阻塞呼叫链路。
     * 线程池参数来自配置，队列有界（无界会让外网慢响应堆爆内存）。
     *
     * <p><b>多实例口径</b>：待投递状态与队列都在本 JVM 内，且事件入口是 AMI——两个实例会各自收到
     * 同一份事件、各自落 PENDING 并重复投递。因此多实例部署必须先解决 AMI 事件选主/按 callId 分区
     * （docs/64 §十 T56d），本处不单独加锁，避免与事件侧重复扣减。</p>
     */
    private ExecutorService newWebhookExecutor(int corePoolSize, int maxPoolSize, int queueCapacity) {
        return new ThreadPoolExecutor(
                corePoolSize, maxPoolSize, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queueCapacity),
                runnable -> {
                    Thread thread = new Thread(runnable, "itxinfei-callcenter-webhook");
                    thread.setDaemon(true);
                    return thread;
                },
                // 与 JDK DiscardOldestPolicy 同语义（丢队首、重投新任务），但丢的同时回写那条记录失败，避免永远停在 pending
                new RejectedExecutionHandler() {
                    @Override
                    public void rejectedExecution(Runnable runnable, ThreadPoolExecutor e) {
                        if (e.isShutdown()) {
                            return;
                        }
                        Runnable oldest = e.getQueue().poll();
                        if (oldest instanceof DeliveryTask dropped) {
                            log.warn("[Webhook] 队列已满丢弃最旧待投递任务 log={} event={} webhook={}",
                                    dropped.logId, dropped.eventType, dropped.subscriberId());
                            long start = System.currentTimeMillis();
                            TenantBroker.runAs(StrUtil.blankToDefault(dropped.tenantCode, "000000"),
                                    tenant -> finishLog(dropped.logId,
                                            new Result(false, null, "discarded: webhook queue full"), start));
                        }
                        e.execute(runnable);
                    }
                });
    }

    /**
     * 提交一个事件：落 PENDING 投递记录后异步推送。
     *
     * @param tenantCode 事件所属租户，异步线程里用它还原上下文
     */
    public void submit(String eventType, String tenantCode, Object data) {
        // AMI 队列事件跑在 AMI 线程上，没有租户上下文；不包 runAs 会让 listEnabled 命中「租户为空不过滤」，
        // 把事件广播给所有租户的订阅。这里显式按事件租户过滤，与后面 createPendingLog/deliver 的口径一致。
        List<WebhookDO> subscribers = TenantBroker.applyAs(
                StrUtil.blankToDefault(tenantCode, "000000"),
                tenant -> webhookDao.listEnabled(eventType));
        if (subscribers.isEmpty()) {
            return;
        }
        String payload;
        try {
            payload = buildPayload(eventType, tenantCode, data);
        } catch (Exception exception) {
            log.warn("[Webhook] 报文序列化失败 event={}: {}", eventType, exception.getMessage());
            return;
        }
        for (WebhookDO subscriber : subscribers) {
            String deliveryId = UUID.randomUUID().toString().replace("-", "");
            Long logId = createPendingLog(subscriber.getId(), eventType, deliveryId, payload, tenantCode);
            if (logId == null) {
                continue;
            }
            try {
                executor.execute(new DeliveryTask(logId, tenantCode, subscriber, eventType, deliveryId, payload));
            } catch (Exception exception) {
                log.warn("[Webhook] 投递任务提交失败 webhook={} event={}: {}",
                        subscriber.getId(), eventType, exception.getMessage());
            }
        }
    }

    /**
     * 手动重投一条历史投递记录（订阅仍存在才允许）。
     *
     * @return 是否重投成功
     */
    public boolean retry(Long logId) {
        WebhookLogDO history = webhookLogDao.getById(logId);
        if (history == null || StrUtil.isBlank(history.getPayload())) {
            return false;
        }
        WebhookDO subscriber = webhookDao.getById(history.getWebhookId());
        if (subscriber == null || !Integer.valueOf(1).equals(subscriber.getEnabled())) {
            return false;
        }
        String tenantCode = history.getTenantCode();
        String deliveryId = StrUtil.blankToDefault(history.getDeliveryId(),
                UUID.randomUUID().toString().replace("-", ""));
        Long newLogId = createPendingLog(subscriber.getId(), history.getEventType(),
                deliveryId, history.getPayload(), tenantCode);
        long start = System.currentTimeMillis();
        Result result = call(subscriber, history.getEventType(), deliveryId, history.getPayload());
        if (newLogId != null) {
            finishLog(newLogId, result, start);
        }
        return result.success;
    }

    private String buildPayload(String eventType, String tenantCode, Object data) throws Exception {
        StringBuilder builder = new StringBuilder(256);
        builder.append('{');
        field(builder, "event", eventType, true);
        field(builder, "tenantCode", StrUtil.nullToEmpty(tenantCode), false);
        // field() 结尾不带逗号，time 前必须显式补逗号，否则拼出 "000000""time" 这种非法 JSON
        builder.append(",\"time\":\"").append(LocalDateTime.now().format(TIME_FORMAT)).append("\",");
        builder.append("\"data\":").append(webhookMapper.writeValueAsString(data));
        builder.append('}');
        return builder.toString();
    }

    private void field(StringBuilder builder, String name, String value, boolean first) {
        if (!first) {
            builder.append(',');
        }
        builder.append('"').append(name).append("\":\"")
                .append(value.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
    }

    private Long createPendingLog(Long webhookId, String eventType, String deliveryId,
                                   String payload, String tenantCode) {
        try {
            WebhookLogDO item = new WebhookLogDO()
                    .setWebhookId(webhookId)
                    .setEventType(eventType)
                    .setDeliveryId(deliveryId)
                    .setPayload(payload)
                    .setSuccess(Boolean.FALSE)
                    .setResponseText("pending");
            TenantBroker.runAs(StrUtil.blankToDefault(tenantCode, "000000"), tenant -> webhookLogDao.save(item));
            return item.getId();
        } catch (Exception exception) {
            log.warn("[Webhook] 投递记录写入失败 webhook={} event={}: {}",
                    webhookId, eventType, exception.getMessage());
            return null;
        }
    }

    private void deliver(String tenantCode, WebhookDO subscriber, String eventType,
                         String deliveryId, String payload, Long logId) {
        long start = System.currentTimeMillis();
        Result result;
        try {
            result = TenantBroker.applyAs(StrUtil.blankToDefault(tenantCode, "000000"),
                    tenant -> call(subscriber, eventType, deliveryId, payload));
        } catch (Exception exception) {
            result = new Result(false, null, exception.getMessage());
        }
        final Result delivered = result;
        try {
            TenantBroker.runAs(StrUtil.blankToDefault(tenantCode, "000000"),
                    tenant -> finishLog(logId, delivered, start));
        } catch (Exception exception) {
            log.warn("[Webhook] 投递结果回写失败 log={}: {}", logId, exception.getMessage());
        }
    }

    private void finishLog(Long logId, Result result, long start) {
        if (logId == null) {
            return;
        }
        WebhookLogDO item = new WebhookLogDO()
                .setId(logId)
                .setStatusCode(result.statusCode)
                .setSuccess(result.success)
                .setResponseText(truncate(result.message))
                .setCostMs((int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - start));
        webhookLogDao.updateById(item);
    }

    /**
     * 发起一次 HTTP POST。出网前先做 SSRF 校验，命中黑名单直接返回失败，不落任何请求。
     */
    private Result call(WebhookDO subscriber, String eventType, String deliveryId, String payload) {
        String blocked = urlValidator.rejectReason(subscriber.getUrl());
        if (blocked != null) {
            return new Result(false, null, "blocked: " + blocked);
        }
        return post(subscriber.getUrl(), subscriber.getSecret(), eventType, deliveryId, payload);
    }

    /**
     * 真正发一次 HTTP POST。地址必须先经 {@link WebhookUrlValidator#resolveVerified} 解析并冻结成快照，
     * 再由 {@link #VERIFIED_DNS} 用这份快照建连——校验与建连共用同一次解析结果，DNS 重绑定无从下手；
     * 没有快照时连接层直接失败（fail-closed），不会静默回落到系统 DNS。
     */
    private Result post(String rawUrl, String secret, String eventType, String deliveryId, String payload) {
        WebhookUrlValidator.ResolvedUrl target = urlValidator.resolveVerified(rawUrl);
        if (target == null) {
            // resolveVerified 与 rejectReason 同源，正常走不到；走到说明地址在两次调用之间被换掉
            return new Result(false, null, "blocked: 推送地址未通过校验");
        }
        VERIFIED_ADDRESS.set(target);
        try {
            HttpPost request = new HttpPost(rawUrl);
            request.setHeader("Content-Type", "application/json; charset=utf-8");
            request.setHeader("X-ITXINFEI-Event", StrUtil.blankToDefault(eventType, "test"));
            request.setHeader("X-ITXINFEI-Delivery", deliveryId);
            if (StrUtil.isNotBlank(secret)) {
                request.setHeader("X-ITXINFEI-Signature", "sha256=" + sign(payload, secret));
            }
            request.setEntity(new StringEntity(payload, StandardCharsets.UTF_8));
            try (CloseableHttpResponse response = httpClient.execute(request)) {
                int status = response.getCode();
                boolean success = status >= 200 && status < 300;
                String body = response.getEntity() == null
                        ? null : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
                return new Result(success, status, truncate(body));
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new Result(false, null, "interrupted: " + exception.getMessage());
        } catch (Exception exception) {
            return new Result(false, null, exception.getClass().getSimpleName() + ": " + exception.getMessage());
        } finally {
            VERIFIED_ADDRESS.remove();
        }
    }

    /** 一次投递的结果，供测试推送与管理层使用 */
    public record DeliveryOutcome(boolean success, Integer statusCode, String message, int costMs) {
    }

    /**
     * 保存期校验：返回拒绝原因（null 表示通过）。订阅新增/修改时调用，避免脏地址入库后再被投递拦截。
     */
    public String checkUrl(String raw) {
        return urlValidator.rejectReason(raw);
    }

    /**
     * 试推一条测试事件到指定地址，不落订阅表，仅用于配置自检。同样先过 SSRF 校验。
     */
    public DeliveryOutcome testDelivery(String url, String secret, String eventType) {
        long start = System.currentTimeMillis();
        String blocked = urlValidator.rejectReason(url);
        if (blocked != null) {
            return new DeliveryOutcome(false, null, "blocked: " + blocked, cost(start));
        }
        // 报文和签名必须基于同一份 body：各生成一次时 time 跨秒会让签名对不上，接收端验签必然失败
        String payload = buildTestPayload(StrUtil.blankToDefault(eventType, "test"));
        Result result = post(url, secret, eventType,
                UUID.randomUUID().toString().replace("-", ""), payload);
        return new DeliveryOutcome(result.success, result.statusCode, result.message, cost(start));
    }

    /** 统一投递耗时计算（毫秒，防溢出），避免调用点重复写保护表达式 */
    private static int cost(long start) {
        return (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - start);
    }

    private String buildTestPayload(String eventType) {
        return "{\"event\":\"" + StrUtil.blankToDefault(eventType, "test")
                + "\",\"data\":{\"test\":true},\"time\":\""
                + LocalDateTime.now().format(TIME_FORMAT) + "\"}";
    }

    /**
     * HmacSHA256(body, secret) 的十六进制串。
     */
    private String sign(String body, String secret) throws Exception {
        Mac mac = Mac.getInstance(HMAC_ALGORITHM);
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }

    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.replaceAll("\\s+", " ").trim();
        return trimmed.length() <= MAX_RESPONSE_CHARS ? trimmed : trimmed.substring(0, MAX_RESPONSE_CHARS);
    }

    private record Result(boolean success, Integer statusCode, String message) {
    }

    /** 待投递任务：携带上下文与投递记录 ID，队列丢弃时可精确回写失败 */
    private final class DeliveryTask implements Runnable {
        private final Long logId;
        private final String tenantCode;
        private final WebhookDO subscriber;
        private final String eventType;
        private final String deliveryId;
        private final String payload;

        DeliveryTask(Long logId, String tenantCode, WebhookDO subscriber, String eventType,
                     String deliveryId, String payload) {
            this.logId = logId;
            this.tenantCode = tenantCode;
            this.subscriber = subscriber;
            this.eventType = eventType;
            this.deliveryId = deliveryId;
            this.payload = payload;
        }

        @Override
        public void run() {
            deliver(tenantCode, subscriber, eventType, deliveryId, payload, logId);
        }

        Long subscriberId() {
            return subscriber.getId();
        }
    }
}
