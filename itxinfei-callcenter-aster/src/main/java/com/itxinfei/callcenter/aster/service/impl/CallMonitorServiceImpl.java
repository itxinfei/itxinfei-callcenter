package com.itxinfei.callcenter.aster.service.impl;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.pojo.vo.monitor.RealtimeMonitorVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.callcenter.aster.realtime.RealtimeCallSession;
import com.itxinfei.callcenter.aster.realtime.RealtimeSessionDirectory;
import com.itxinfei.callcenter.aster.realtime.RealtimeSessionRegistry;
import com.itxinfei.callcenter.aster.service.ICallMonitorService;
import com.itxinfei.callcenter.aster.service.ICallSeatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.util.Fc;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 主管实时监控：坐席与队列直接复用工作台看板口径，实时会话读进程内注册表。
 * <p>不查 AMI、不推送事件，属于“能看清当前状态”的只读快照。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallMonitorServiceImpl implements ICallMonitorService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int LAST_TEXT_LIMIT = 80;
    /** 内部聚合请求标记：被标记的请求只返回本机快照，避免聚合递归 */
    private static final String INTERNAL_HEADER = "X-Internal-Request";
    /** 跨实例转发超时（监控/挂断都是轻量操作） */
    private static final Duration FORWARD_TIMEOUT = Duration.ofSeconds(3);

    private final ICallSeatService callSeatService;
    private final RealtimeSessionRegistry sessionRegistry;
    private final RealtimeSessionDirectory sessionDirectory;
    private final ObjectMapper objectMapper;

    /** 跨实例 HTTP 客户端（监控聚合与挂断转发共用，无第三方依赖） */
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(FORWARD_TIMEOUT)
            .build();

    @Override
    public RealtimeMonitorVO realtime(boolean internal) {
        SeatWorkbenchVO board = callSeatService.board();

        RealtimeMonitorVO vo = new RealtimeMonitorVO();
        vo.setGeneratedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        vo.setSummary(board.getSummary());
        vo.setSeats(board.getSeats());
        vo.setQueues(board.getQueues());

        List<RealtimeMonitorVO.SessionRow> rows = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (RealtimeCallSession session : sessionRegistry.list()) {
            if (session == null || Fc.isBlank(session.getChannelName()) || session.isOver()) {
                continue;
            }
            RealtimeMonitorVO.SessionRow row = new RealtimeMonitorVO.SessionRow();
            row.setChannel(session.getChannelName());
            if (session.getTurnContext() != null && session.getTurnContext().getConfig() != null) {
                row.setAgentId(session.getTurnContext().getConfig().getAgentId());
                row.setModel(session.getTurnContext().getConfig().getModel());
            }
            row.setPhase(session.getPhase() == null ? "" : session.getPhase().name());
            long startedAt = sessionRegistry.startedAt(session.getChannelName());
            row.setStartedAt(startedAt > 0
                    ? Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).format(TIME_FORMAT)
                    : "");
            row.setDurationSeconds(startedAt > 0 ? Math.max(0, (now - startedAt) / 1000) : 0);
            row.setLastUserText(truncate(session.getLastUserText()));
            rows.add(row);
        }
        // 多实例部署：聚合其他存活实例的实时会话行（内部请求只回本机，防止递归聚合）
        if (!internal) {
            aggregateRemoteSessions(rows);
        }
        rows.sort(Comparator.comparingLong(RealtimeMonitorVO.SessionRow::getDurationSeconds).reversed());
        vo.setSessions(rows);
        vo.setSessionCount(rows.size());
        return vo;
    }

    private void aggregateRemoteSessions(List<RealtimeMonitorVO.SessionRow> rows) {
        for (RealtimeSessionDirectory.InstanceRef ref : sessionDirectory.remoteInstances()) {
            RealtimeMonitorVO remote = fetchVo(ref.getBaseUrl() + "/monitor/realtime", RealtimeMonitorVO.class);
            if (remote != null && Fc.isNotEmpty(remote.getSessions())) {
                rows.addAll(remote.getSessions());
            }
        }
    }

    @Override
    public boolean hangupSession(String channel) {
        if (Fc.isBlank(channel)) {
            return false;
        }
        String key = channel.trim();
        RealtimeCallSession session = sessionRegistry.get(key);
        if (session != null && !session.isOver()) {
            session.forceHangup();
            log.info("[Monitor] 主管强制挂断实时会话, channel={}", key);
            return true;
        }
        // 本实例无该会话：按目录把挂断请求转发到承载实例，实现多实例下任意入口均可挂断
        RealtimeSessionDirectory.InstanceRef owner = sessionDirectory.ownerOf(key);
        if (owner == null || sessionDirectory.isLocal(owner)) {
            return false;
        }
        JsonNode data = postForJson(owner.getBaseUrl() + "/monitor/session/hangup?channel=" + encode(key));
        boolean hung = data != null && data.path("data").asBoolean(false);
        log.info("[Monitor] 跨实例挂断实时会话, channel={}, owner={}, hung={}", key, owner.getInstanceId(), hung);
        return hung;
    }

    /** GET 并解析 {@code {status,data}} 包装的响应，失败返回 null（对端不可达时聚合降级为仅本机） */
    private <T> T fetchVo(String url, Class<T> type) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(FORWARD_TIMEOUT)
                    .header(INTERNAL_HEADER, "1")
                    .GET()
                    .build();
            String body = sendWithRetry(request);
            return body == null ? null : parseData(body, type);
        } catch (Exception e) {
            log.warn("[Monitor] 跨实例聚合失败, url={}, err={}", url, e.getMessage());
            return null;
        }
    }

    /** POST 表单参数并解析原始响应体，失败返回 null */
    private JsonNode postForJson(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(FORWARD_TIMEOUT)
                    .header(INTERNAL_HEADER, "1")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            String body = sendWithRetry(request);
            return body == null ? null : objectMapper.readTree(body);
        } catch (Exception e) {
            log.warn("[Monitor] 跨实例转发失败, url={}, err={}", url, e.getMessage());
            return null;
        }
    }

    /**
     * 发送一次并在瞬时失败时重试一次：多实例部署下对端可能正在发布/GC，
     * 单次抖动不应让监控聚合整页降级成仅本机。
     */
    private String sendWithRetry(HttpRequest request) throws Exception {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString()).body();
        } catch (Exception first) {
            log.debug("[Monitor] 首次请求失败，重试一次, err={}", first.getMessage());
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString()).body();
        }
    }

    private <T> T parseData(String body, Class<T> type) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        if (!root.path("status").asBoolean(false)) {
            return null;
        }
        return objectMapper.treeToValue(root.path("data"), type);
    }

    private String encode(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }

    private String truncate(String text) {
        if (Fc.isBlank(text)) {
            return "";
        }
        String value = text.trim();
        return value.length() <= LAST_TEXT_LIMIT ? value : value.substring(0, LAST_TEXT_LIMIT) + "…";
    }
}
