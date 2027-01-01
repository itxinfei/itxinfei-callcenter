package com.itxinfei.callcenter.aster.realtime;

import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskInstanceProperties;
import com.itxinfei.callcenter.platform.util.Fc;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RMapCache;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 实时会话多实例目录：把「通道名 → 承载实例」写入 Redis，支撑跨实例的监控聚合与强制挂断转发。
 * <br/>
 * 数据面：
 * <ul>
 *   <li>{@code itxinfei-callcenter:realtime:sessions}：field=通道名，value=实例 JSON，逐条 TTL {@value #ENTRY_TTL_SECONDS}s，
 *       会话注销立即删除，实例宕机最迟 TTL 后自然过期，不会留下脏路由。</li>
 *   <li>{@code itxinfei-callcenter:realtime:instances}：field=实例ID，value=baseUrl，同样逐条 TTL，仅用于枚举对端实例做聚合。</li>
 * </ul>
 * 心跳：{@link #heartbeat()} 每 15 秒以本机注册表为准重写通道映射并续期自身实例条目。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeSessionDirectory {

    /** 逐条 TTL（秒）：心跳周期 15s，30s 意味着漏发一次心跳仍有效，连续两次失联才过期 */
    public static final long ENTRY_TTL_SECONDS = 30L;

    private static final String SESSIONS_KEY = "itxinfei-callcenter:realtime:sessions";
    private static final String INSTANCES_KEY = "itxinfei-callcenter:realtime:instances";

    private final RedissonClient redissonClient;
    private final RealtimeSessionRegistry sessionRegistry;
    private final AsteriskInstanceProperties properties;
    private final ObjectMapper objectMapper;
    @Value("${server.port:9999}")
    private int serverPort;

    /** 本实例标识 */
    private String instanceId;

    /** 本实例对外根地址 */
    private String baseUrl;

    /** 单个实例引用 */
    @Data
    @lombok.AllArgsConstructor
    @lombok.NoArgsConstructor
    public static class InstanceRef {
        private String instanceId;
        private String baseUrl;
    }

    @PostConstruct
    public void init() {
        String host = resolveHost();
        this.instanceId = Fc.isBlank(properties.getInstanceId())
                ? host + ":" + serverPort : properties.getInstanceId().trim();
        this.baseUrl = normalize(Fc.isBlank(properties.getBaseUrl())
                ? "http://" + host + ":" + serverPort : properties.getBaseUrl());
        log.info("[Monitor] 实例注册就绪, instanceId={}, baseUrl={}", instanceId, baseUrl);
    }

    /** 会话上线：登记通道归属 */
    public void register(String channelName) {
        if (Fc.isBlank(channelName)) {
            return;
        }
        try {
            sessions().put(channelName, refJson(new InstanceRef(instanceId, baseUrl)), ENTRY_TTL_SECONDS, TimeUnit.SECONDS);
            instances().put(instanceId, baseUrl, ENTRY_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[Monitor] 会话登记失败, channel={}, err={}", channelName, e.getMessage());
        }
    }

    /** 会话下线：删除通道归属 */
    public void unregister(String channelName) {
        if (Fc.isBlank(channelName)) {
            return;
        }
        try {
            sessions().remove(channelName);
        } catch (Exception e) {
            log.warn("[Monitor] 会话注销失败, channel={}, err={}", channelName, e.getMessage());
        }
    }

    /**
     * 查询通道当前归属实例
     *
     * @return 归属实例；未登记或已过期返回 {@code null}
     */
    public InstanceRef ownerOf(String channelName) {
        if (Fc.isBlank(channelName)) {
            return null;
        }
        try {
            String json = sessions().get(channelName);
            return Fc.isBlank(json) ? null : objectMapper.readValue(json, InstanceRef.class);
        } catch (Exception e) {
            log.warn("[Monitor] 会话归属查询失败, channel={}, err={}", channelName, e.getMessage());
            return null;
        }
    }

    /** 本实例是否就是该通道属主 */
    public boolean isLocal(InstanceRef ref) {
        return ref != null && instanceId.equals(ref.getInstanceId());
    }

    /** 除本实例外的存活对端实例（baseUrl 去重） */
    public List<InstanceRef> remoteInstances() {
        List<InstanceRef> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        try {
            Map<String, String> all = instances().readAllMap();
            for (String id : all.keySet()) {
                if (instanceId.equals(id)) {
                    continue;
                }
                String url = all.get(id);
                if (Fc.isNotBlank(url) && seen.add(url)) {
                    result.add(new InstanceRef(id, url));
                }
            }
        } catch (Exception e) {
            log.warn("[Monitor] 对端实例枚举失败, err={}", e.getMessage());
        }
        return result;
    }

    /** 心跳：以本机注册表为准刷新通道映射，并给自身实例条目续期 */
    @Scheduled(fixedDelay = 15_000L)
    @SchedulerLock(name = "RealtimeSessionDirectory#heartbeat")
    public void heartbeat() {
        try {
            RMapCache<String, String> sessionMap = sessions();
            RMapCache<String, String> instanceMap = instances();
            for (RealtimeCallSession session : sessionRegistry.list()) {
                if (session == null || Fc.isBlank(session.getChannelName())) {
                    continue;
                }
                sessionMap.put(session.getChannelName(), refJson(new InstanceRef(instanceId, baseUrl)),
                        ENTRY_TTL_SECONDS, TimeUnit.SECONDS);
            }
            instanceMap.put(instanceId, baseUrl, ENTRY_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[Monitor] 实例心跳失败, err={}", e.getMessage());
        }
    }

    private RMapCache<String, String> sessions() {
        return redissonClient.getMapCache(SESSIONS_KEY);
    }

    private RMapCache<String, String> instances() {
        return redissonClient.getMapCache(INSTANCES_KEY);
    }

    private String refJson(InstanceRef ref) throws Exception {
        return objectMapper.writeValueAsString(ref);
    }

    private String resolveHost() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    private String normalize(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
