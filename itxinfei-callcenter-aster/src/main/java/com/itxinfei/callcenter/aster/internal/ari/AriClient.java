package com.itxinfei.callcenter.aster.internal.ari;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAmiProperties;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAriProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Asterisk ARI REST 客户端：只封装通道级媒体操作（保持音乐、静音）。
 * <p>相比 AMI {@code Redirect} 拆桥重定向，ARI 直接在通道上生效，不拆桥、没有
 * 100–300ms 的往返断音，客户侧无感。<b>前提是通道在 Stasis 应用内</b>——传统 dialplan
 * 建立的通道调用一律返回 {@code 409 Channel not in Stasis application}，由调用方
 * 回退 AMI Redirect（默认配置即关闭本客户端）。通道名必须先做 URL 编码再拼接
 * （如 {@code PJSIP/1000-00000001} → {@code PJSIP%2F1000-00000001}）：
 * 通道名普遍含 {@code /}，裸拼会被 ARI 的路由切成多段路径，资源必然 404
 * （2027-01-02 实测：{@code /ari/channels/PJSIP/3001-00000002/mute} 返回
 * {@code 404 Resource not found}，通道当时确实在线）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@RequiredArgsConstructor
public class AriClient {

    private static final String CHANNEL_PATH = "/ari/channels/";

    private final AsteriskAriProperties ariProperties;
    private final AsteriskAmiProperties amiProperties;

    /**
     * 向通道播放等待音乐（保持），通道保持原有桥接，对端不拆桥。
     */
    public void startMoh(String channelId) {
        exchange(HttpRequest.post(actionUrl(channelId, "moh")), "ARI 开始保持音");
    }

    /**
     * 停止等待音乐，通道恢复原来的双向媒体。
     */
    public void stopMoh(String channelId) {
        exchange(HttpRequest.delete(actionUrl(channelId, "moh")), "ARI 停止保持音");
    }

    /**
     * 双向静音通道（保持期间坐席腿用，避免坐席侧声音漏进通话）。
     */
    public void mute(String channelId) {
        exchange(HttpRequest.post(actionUrl(channelId, "mute?direction=both")), "ARI 静音");
    }

    /**
     * 取消通道静音。
     */
    public void unmute(String channelId) {
        exchange(HttpRequest.delete(actionUrl(channelId, "mute?direction=both")), "ARI 取消静音");
    }

    private String actionUrl(String channelId, String action) {
        String host = ariProperties.getHost();
        if (host == null || host.isBlank()) {
            // 没单独配 ARI 地址时跟 AMI 同机（部署里两者在同一台 Asterisk）
            host = amiProperties.getHost();
        }
        return "http://" + host + ":" + ariProperties.getPort() + CHANNEL_PATH
                + encode(channelId) + "/" + action;
    }

    /**
     * 通道名转义成单段 URL 路径：{@code PJSIP/1000-00000001} → {@code PJSIP%2F1000-00000001}。
     * <p>用 {@code URLEncoder} 而非手写替换，把 {@code /}、{@code ;}、{@code @@} 等
     * 通道名常见字符一次处理干净；通道名不含空格，{@code +} 号问题不存在。</p>
     */
    private static String encode(String channelId) {
        try {
            return java.net.URLEncoder.encode(channelId, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            // UTF-8 是必支持字符集，正常走不到；真出错也不改变原值语义，交给 ARI 报 404
            return channelId;
        }
    }

    private void exchange(HttpRequest request, String action) {
        HttpResponse response = request
                .basicAuth(ariProperties.getUsername(), ariProperties.getPassword())
                .timeout(ariProperties.getTimeoutMs())
                .execute();
        int status = response.getStatus();
        if (status >= 200 && status < 300) {
            log.info("{}, channel={}, http={}", action, request.getUrl(), status);
            return;
        }
        String body = response.body();
        if (body != null && body.length() > 200) {
            body = body.substring(0, 200);
        }
        throw new IllegalStateException(action + "失败, channel=" + request.getUrl()
                + ", http=" + status + ", body=" + body);
    }
}
