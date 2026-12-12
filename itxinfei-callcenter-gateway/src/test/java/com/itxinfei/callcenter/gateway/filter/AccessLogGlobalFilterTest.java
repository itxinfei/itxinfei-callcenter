package com.itxinfei.callcenter.gateway.filter;

import com.itxinfei.callcenter.gateway.gateway.reactive.RecorderServerHttpRequestDecorator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;

import static com.itxinfei.callcenter.gateway.filter.CachePostBodyFilter.CACHED_REQUEST_BODY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 网关访问日志过滤器：
 * <ul>
 *   <li>actuator endpoint 路径直接放行不记日志</li>
 *   <li>正常请求包装成 Recorder 装饰器，并把 CachePostBody 缓存的 body 消费掉（读完即删）</li>
 *   <li>原 URL 拼接 = rawPath + query 参数</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccessLogGlobalFilterTest {

    @Mock
    private WebEndpointProperties endpointProperties;
    @Mock
    private GatewayFilterChain chain;

    private AccessLogGlobalFilter filter;

    @BeforeEach
    void setUp() {
        when(chain.filter(any(ServerWebExchange.class))).thenAnswer(inv -> Mono.empty());
        filter = new AccessLogGlobalFilter(endpointProperties);
    }

    private MockServerWebExchange exchange(String path) {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("http://localhost" + path).build());
        Route route = Route.async().id("itxinfei-callcenter-call").uri("lb://itxinfei-callcenter-call").order(0)
                .asyncPredicate(ex -> Mono.just(true)).build();
        exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
        return exchange;
    }

    @Test
    void endpointPathBypassesLogging() {
        when(endpointProperties.getBasePath()).thenReturn("/actuator");
        MockServerWebExchange exchange = exchange("/actuator/health");

        filter.filter(exchange, chain).block();

        // 原样透传：request 没被 Recorder 包装
        ServerWebExchange passed = captorValue();
        assertInstanceOf(org.springframework.http.server.reactive.ServerHttpRequest.class,
                passed.getRequest(), "仍是请求对象");
        assertFalse(passed.getRequest() instanceof RecorderServerHttpRequestDecorator,
                "endpoint 请求不该被日志装饰器包装");
    }

    @Test
    void normalRequestIsWrappedAndCachedBodyConsumed() {
        when(endpointProperties.getBasePath()).thenReturn("/actuator");
        MockServerWebExchange exchange = exchange("/itxinfei-callcenter-call/calling/seat");
        exchange.getAttributes().put(CACHED_REQUEST_BODY, "{\"a\":1}");

        filter.filter(exchange, chain).block();

        ServerWebExchange passed = captorValue();
        assertInstanceOf(RecorderServerHttpRequestDecorator.class, passed.getRequest(),
                "正常请求应被日志装饰器包装");
        // 日志读完缓存 body 后立即移除，避免同属性跨过滤器残留
        assertFalse(exchange.getAttributes().containsKey(CACHED_REQUEST_BODY), "缓存 body 应被消费并移除");
    }

    private ServerWebExchange captorValue() {
        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        return captor.getValue();
    }

    @Test
    void originalUrlJoinsRawPathAndQueryParams() {
        RecorderServerHttpRequestDecorator request = mock(RecorderServerHttpRequestDecorator.class);
        when(request.getURI()).thenReturn(URI.create("/itxinfei-callcenter-call/calling/seat"));
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("page", "1");
        params.add("size", "10");
        when(request.getQueryParams()).thenReturn(params);

        assertEquals("/itxinfei-callcenter-call/calling/seat?page=1&size=10",
                AccessLogGlobalFilter.getOriginalRequestUrl(request));
    }

    @Test
    void orderRunsAtHighestPlusTen() {
        assertEquals(Ordered.HIGHEST_PRECEDENCE + 10, filter.getOrder());
    }
}
