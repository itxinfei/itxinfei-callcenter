package com.itxinfei.callcenter.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

import static com.itxinfei.callcenter.gateway.filter.CachePostBodyFilter.CACHED_REQUEST_BODY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CachePostBodyFilter} 的口径：
 * <ul>
 *   <li>POST/PUT/PATCH 请求读出 body 存入 exchange 属性，并用装饰器让 body 可被下游重复读</li>
 *   <li>GET 等请求直接透传，不碰 body</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CachePostBodyFilterTest {

    private static final String URI = "http://localhost/itxinfei-callcenter-call/calling/seat";

    @Mock
    private GatewayFilterChain chain;

    private CachePostBodyFilter filter;

    @BeforeEach
    void setUp() {
        when(chain.filter(any(ServerWebExchange.class))).thenAnswer(inv -> Mono.empty());
        filter = new CachePostBodyFilter();
    }

    private ServerWebExchange passed() {
        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        return captor.getValue();
    }

    @Test
    void postBodyIsCachedAndReplayedForDownstream() {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.post(URI).body("{\"x\":1}"));

        filter.filter(exchange, chain).block();

        // 原始 exchange 上留下缓存属性
        assertEquals("{\"x\":1}", exchange.getAttributes().get(CACHED_REQUEST_BODY));

        // 下游拿到的请求能重新读出同一 body（否则日志/审计只能读一次）
        ServerWebExchange passed = passed();
        DataBuffer buffer = passed.getRequest().getBody().blockFirst();
        assertNotNull(buffer, "下游应能读到被缓存的 body");
        byte[] bytes = new byte[buffer.readableByteCount()];
        buffer.read(bytes);
        assertEquals("{\"x\":1}", new String(bytes, StandardCharsets.UTF_8));
    }

    @Test
    void putBodyIsCachedToo() {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.put(URI + "/1").body("{\"y\":2}"));

        filter.filter(exchange, chain).block();

        assertEquals("{\"y\":2}", exchange.getAttributes().get(CACHED_REQUEST_BODY));
    }

    @Test
    void getPassesThroughWithoutCachingBody() {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get(URI).build());

        filter.filter(exchange, chain).block();

        assertFalse(exchange.getAttributes().containsKey(CACHED_REQUEST_BODY), "GET 不该缓存 body");
        assertSame(exchange, passed(), "GET 应原样透传 exchange");
    }
}
