package com.itxinfei.callcenter.aster.tripartite.dianxin;

import jakarta.websocket.ClientEndpointConfig;
import jakarta.websocket.Endpoint;
import jakarta.websocket.WebSocketContainer;

import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 电信 WebSocket 建连辅助（O-AI-01 / O-T17-02）。
 * <p>
 * JSR-356 容器默认 {@code connectTimeout=0}（无限），TCP 层只能靠操作系统超时兜底；
 * 这里把 {@code connectToServer} 放进带超时的 Future，超时时抛明确文案，避免调用线程无限期挂住。
 * <p>
 * 说明：超时后底层容器任务可能仍在阻塞（规范未提供取消语义），属于可接受的折中——
 * 上层链路不再被拖死，异常由既有兜底逻辑处理。
 *
 * @author itxinfei（心飞为你飞）
 */
final class DianxinWebSocketConnector {

    private DianxinWebSocketConnector() {
    }

    /**
     * 建立连接，超时抛 {@link IllegalStateException}；{@code timeoutSeconds} 为空或 &lt;=0 时退化为同步直连。
     */
    static void connect(WebSocketContainer container, Endpoint endpoint, ClientEndpointConfig config,
                        URI uri, Integer timeoutSeconds, String scene) {
        if (timeoutSeconds == null || timeoutSeconds <= 0) {
            connect(container, endpoint, config, uri);
            return;
        }
        try {
            CompletableFuture.supplyAsync(() -> {
                        connect(container, endpoint, config, uri);
                        return null;
                    })
                    .get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new IllegalStateException("[dianxin-" + scene + "] WebSocket 建连超时（" + timeoutSeconds + "s）", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("[dianxin-" + scene + "] WebSocket 建连被中断", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new IllegalStateException("[dianxin-" + scene + "] WebSocket 建连失败: " + cause.getMessage(), cause);
        }
    }

    /**
     * JSR-356 的 connectToServer 声明受检异常 {@link jakarta.websocket.DeploymentException}，
     * 这里统一转成运行时异常，便于放进 Future 与既有兜底逻辑处理。
     */
    private static void connect(WebSocketContainer container, Endpoint endpoint, ClientEndpointConfig config, URI uri) {
        try {
            container.connectToServer(endpoint, config, uri);
        } catch (Exception e) {
            throw new IllegalStateException("[dianxin] WebSocket 建连被拒绝: " + e.getMessage(), e);
        }
    }

}
