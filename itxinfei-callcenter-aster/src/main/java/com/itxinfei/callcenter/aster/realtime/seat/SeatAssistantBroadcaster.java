package com.itxinfei.callcenter.aster.realtime.seat;

import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.platform.util.Fc;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RTopic;
import org.redisson.api.RedissonClient;
import org.redisson.api.listener.MessageListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.WebAsyncUtils;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 坐席实时助手的跨实例事件管道。
 * <ul>
 *   <li>发布侧：{@link #publish(SeatAssistantEvent)} 把事件 JSON 发到 Redisson 主题 {@code itxinfei-callcenter:seat-assistant}；
 *       Redis 不可用时仅告警，不阻断通话主流程。</li>
 *   <li>订阅侧：每个实例启动时监听主题，把命中本机 SSE 连接（按 linkedId 过滤）的事件推给坐席浏览器。</li>
 * </ul>
 * SSE 传输沿用 {@code /call-control/stream} 验证过的做法：直接持有 Servlet 异步上下文 + DeferredResult，
 * 不用 Spring SseEmitter（历史口径：Undertow 时期会把一次性响应立刻以 Content-Length 关闭；现容器为 Tomcat，做法保留）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeatAssistantBroadcaster {

    public static final String TOPIC = "itxinfei-callcenter:seat-assistant";

    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;

    /** 本机 SSE 客户端（按 linkedId 过滤，一线程一连接） */
    private final List<SseClient> clients = new CopyOnWriteArrayList<>();

    /** 事件 ID 只用于断线重连提示，不保证全局有序 */
    private final AtomicLong eventSequence = new AtomicLong();

    @PostConstruct
    public void subscribe() {
        try {
            RTopic topic = redissonClient.getTopic(TOPIC);
            MessageListener<String> listener = (channel, message) -> deliver(message);
            topic.addListener(String.class, listener);
            log.info("[SeatAssistant] 已订阅坐席助手事件主题 {}", TOPIC);
        } catch (Exception e) {
            log.warn("[SeatAssistant] 订阅失败，坐席助手降级为不推送, err={}", e.getMessage());
        }
    }

    /**
     * 发布事件到全部实例（Redis 异常只告警，不影响通话）
     */
    public void publish(SeatAssistantEvent event) {
        if (event == null || Fc.isBlank(event.getLinkedId())) {
            return;
        }
        try {
            redissonClient.getTopic(TOPIC).publish(objectMapper.writeValueAsString(event));
        } catch (Exception e) {
            log.warn("[SeatAssistant] 事件发布失败, type={}, linkedId={}, err={}",
                    event.getType(), event.getLinkedId(), e.getMessage());
        }
    }

    /** 把主题消息投递给本机匹配的 SSE 连接 */
    private void deliver(String message) {
        if (Fc.isBlank(message)) {
            return;
        }
        try {
            SeatAssistantEvent event = objectMapper.readValue(message, SeatAssistantEvent.class);
            for (SseClient client : clients) {
                if (client.matches(event.getLinkedId())) {
                    client.send("assistant", eventSequence.incrementAndGet(), message);
                }
            }
        } catch (Exception e) {
            log.warn("[SeatAssistant] 事件投递失败, err={}", e.getMessage());
        }
    }

    /**
     * 建立坐席单屏 SSE 连接（资格校验由调用方完成）。
     */
    public void openStream(String linkedId, HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Connection", "keep-alive");

        AsyncContext asyncContext;
        DeferredResult<Void> deferred = new DeferredResult<>(null);
        try {
            WebAsyncUtils.getAsyncManager(request).startDeferredResultProcessing(deferred);
            asyncContext = request.getAsyncContext();
        } catch (Exception exception) {
            throw new IOException("SSE 异步上下文启动失败", exception);
        }
        asyncContext.setTimeout(0);
        PrintWriter writer = response.getWriter();
        SseClient client = new SseClient(linkedId, asyncContext, deferred, writer);
        clients.add(client);
        try {
            client.send("ready", null, objectMapper.writeValueAsString(
                    java.util.Map.of("linkedId", linkedId, "timestamp", System.currentTimeMillis())));
        } catch (Exception exception) {
            log.warn("[SeatAssistant] SSE 建立失败: {}", exception.getMessage());
            client.close();
        }
    }

    /** 心跳只发注释行，避免中间代理掐掉空闲长连接 */
    @Scheduled(fixedDelay = 20000L)
    @SchedulerLock(name = "SeatAssistantBroadcaster#heartbeat")
    public void heartbeat() {
        for (SseClient client : clients) {
            client.comment("ping");
        }
    }

    /**
     * 一个坐席单屏 SSE 客户端，只接收自己订阅的 linkedId。
     */
    private final class SseClient {
        private final String linkedId;
        private final AsyncContext asyncContext;
        private final DeferredResult<Void> deferred;
        private final PrintWriter writer;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private SseClient(String linkedId, AsyncContext asyncContext, DeferredResult<Void> deferred, PrintWriter writer) {
            this.linkedId = linkedId;
            this.asyncContext = asyncContext;
            this.deferred = deferred;
            this.writer = writer;
        }

        private boolean matches(String eventLinkedId) {
            return linkedId != null && linkedId.equals(eventLinkedId);
        }

        private boolean send(String eventName, Long eventId, String data) {
            synchronized (this) {
                if (closed.get()) {
                    return false;
                }
                try {
                    if (eventId != null) {
                        writer.write("id:" + eventId + "\n");
                    }
                    if (eventName != null) {
                        writer.write("event:" + eventName + "\n");
                    }
                    for (String line : data.split("\n", -1)) {
                        writer.write("data:" + line + "\n");
                    }
                    writer.write("\n");
                    writer.flush();
                    return true;
                } catch (Exception exception) {
                    log.debug("[SeatAssistant] SSE 客户端已断开: {}", exception.getMessage());
                    close();
                    return false;
                }
            }
        }

        private void comment(String comment) {
            synchronized (this) {
                if (closed.get()) {
                    return;
                }
                try {
                    writer.write(":" + comment + "\n\n");
                    writer.flush();
                } catch (Exception exception) {
                    log.debug("[SeatAssistant] SSE 心跳失败，关闭连接: {}", exception.getMessage());
                    close();
                }
            }
        }

        private void close() {
            if (closed.compareAndSet(false, true)) {
                clients.remove(this);
                try {
                    deferred.setResult(null);
                } catch (Exception ignored) {
                    try {
                        asyncContext.complete();
                    } catch (Exception alsoIgnored) {
                        // 客户端已断开时 complete 可能抛 IllegalStateException，忽略即可
                    }
                }
            }
        }
    }
}
