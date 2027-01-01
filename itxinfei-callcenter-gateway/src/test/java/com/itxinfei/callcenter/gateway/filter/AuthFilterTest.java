package com.itxinfei.callcenter.gateway.filter;

import com.alibaba.fastjson2.JSON;
import tools.jackson.databind.ObjectMapper;
import com.itxinfei.callcenter.gateway.gateway.service.RoleService;
import com.itxinfei.callcenter.gateway.gateway.utils.ExculdesUrl;
import com.itxinfei.callcenter.gateway.gateway.utils.TokenUtil;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_DATA_SCOPE_KEY;
import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_URL_KEY;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.HEADER_MENU;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 网关 {@link AuthFilter} 的鉴权分支（响应式）：
 * <ul>
 *   <li>无令牌：IP 白名单放行并回写来源 IP；匿名角色命中放行并带 ANONYMOUS 头；其余 401</li>
 *   <li>未携带客户端头时不硬抛异常，按缺失令牌返回 401（避免被网关包装成 502）</li>
 *   <li>有令牌：Redis 失效 401；白名单跳过鉴权；超管直接放行并透传数据权限；非超管未授权 403</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthFilterTest {

    private static final String ROUTE_ID = "itxinfei-callcenter-call";
    private static final String TOKEN = "t1";

    @Mock
    private RedisService redisService;
    @Mock
    private RoleService roleClient;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private AuthProperties authProperties;
    @Mock
    private GatewayFilterChain chain;

    private AuthFilter filter;

    @BeforeEach
    void setUp() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"code\":401}");
        when(chain.filter(any(ServerWebExchange.class))).thenAnswer(inv -> Mono.empty());
        filter = new AuthFilter(redisService, roleClient, objectMapper, authProperties);
    }

    /** 构造带路由属性的 exchange，path 形如 /{routeId}/calling/seat */
    private MockServerWebExchange exchange(String path, String... headerPairs) {
        return exchangeOnRoute(ROUTE_ID, path, headerPairs);
    }

    /** 同上，并指定对端地址（白名单判定只认这个地址） */
    private MockServerWebExchange exchange(String path, InetSocketAddress remoteAddress, String... headerPairs) {
        return exchangeOnRoute(ROUTE_ID, path, remoteAddress, headerPairs);
    }

    /** 指定路由 id 的 exchange：内部接口用例需要让 path 前缀与真实路由一致（如 /itxinfei-callcenter-log/log/saveLoginLog） */
    private MockServerWebExchange exchangeOnRoute(String routeId, String path, String... headerPairs) {
        return exchangeOnRoute(routeId, path, null, headerPairs);
    }

    private MockServerWebExchange exchangeOnRoute(String routeId, String path, InetSocketAddress remoteAddress, String... headerPairs) {
        MockServerHttpRequest.BaseBuilder<?> builder = MockServerHttpRequest.get("http://localhost" + path);
        if (remoteAddress != null) {
            builder.remoteAddress(remoteAddress);
        }
        for (int i = 0; i < headerPairs.length; i += 2) {
            builder.header(headerPairs[i], headerPairs[i + 1]);
        }
        MockServerWebExchange exchange = MockServerWebExchange.from(builder.build());
        // 新版 SC gateway 的同步 Builder 已无 predicate 方法，只能用 AsyncBuilder
        Route route = Route.async()
                .id(routeId)
                .uri("lb://" + routeId)
                .order(0)
                .asyncPredicate(exchangePredicate -> Mono.just(true))
                .build();
        exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
        return exchange;
    }

    private String body(MockServerWebExchange exchange) {
        return exchange.getResponse().getBodyAsString().block();
    }

    private ServerWebExchange passedExchange() {
        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        return captor.getValue();
    }

    @Test
    void ipWhitelistPassesAndCarriesIpHeader() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/calling/seat",
                new InetSocketAddress("10.1.1.1", 1234));
        when(authProperties.getWhileIp()).thenReturn(List.of("10.1.1.1"));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(null);
            // 白名单取对端真实地址（不再读可伪造的转发头），remoteAddress 已固定在 10.1.1.1

            filter.filter(exchange, chain).block();
        }

        assertEquals("10.1.1.1",
                passedExchange().getRequest().getHeaders().getFirst(TokenConstant.PASS_HEADER_NAME));
    }

    @Test
    void expiredTokenReturns401() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/calling/seat");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(false);

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(mock(Claims.class));

            filter.filter(exchange, chain).block();
        }

        assertEquals(401, exchange.getResponse().getStatusCode().value());
        assertTrue(body(exchange).contains("\"code\":401"), "实际 body: " + body(exchange));
    }

    @Test
    void rootRoleTokenPassesAndCarriesDataScope() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/calling/seat",
                HEADER_MENU, "ITXINFEI_CALLCENTER_PAGE_SEAT");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(true);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);
        when(valueOps.get(TOKEN_DATA_SCOPE_KEY + TOKEN))
                .thenReturn(Map.of("ITXINFEI_CALLCENTER_PAGE_SEAT", List.of("self")));

        Claims claims = mock(Claims.class);
        when(claims.get(eq("roleIds"), eq(List.class))).thenReturn(List.of(RoleConstant.ROOT_ID));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(claims);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));

            filter.filter(exchange, chain).block();
        }

        ServerWebExchange passed = passedExchange();
        assertEquals(JSON.toJSONString(List.of("self")),
                passed.getRequest().getHeaders().getFirst(TokenConstant.DATA_SCOPE_NAME));
        assertEquals("", passed.getRequest().getHeaders().getFirst(TokenConstant.PASS_HEADER_NAME));
    }

    @Test
    void skipUrlWithValidTokenSkipsAuthCheck() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/auth/login");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(true);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            // 令牌存在但签名解析不出（claims=null），白名单路径也不该因此 403
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(null);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));
            when(authProperties.getSkipUrl()).thenReturn(List.of());

            filter.filter(exchange, chain).block();
        }

        verify(chain).filter(any(ServerWebExchange.class));
    }

    @Test
    void skipUrlWithExpiredTokenStillPasses() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/auth/login");
        // 令牌在 Redis 已不存在（失效/被踢），白名单地址也不该因此被 401 拦死
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(false);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));
            when(authProperties.getSkipUrl()).thenReturn(List.of());

            filter.filter(exchange, chain).block();

            // 白名单路径不需要解析令牌，失效令牌直接忽略
            jwt.verify(() -> JwtUtil.parseJwt(any()), org.mockito.Mockito.never());
        }

        verify(chain).filter(any(ServerWebExchange.class));
    }

    @Test
    void noTokenNoMatchReturnsMissingToken401() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/calling/seat");
        when(authProperties.getWhileIp()).thenReturn(List.of());
        when(authProperties.getSkipUrl()).thenReturn(List.of());
        when(roleClient.queryUrlByRole(RoleConstant.ANONYMOUS_ID, "c1"))
                .thenReturn(Mono.just(List.of("/other/**")));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(null);
            token.when(() -> TokenUtil.getClientCodeFromHeader(exchange.getRequest())).thenReturn("c1");
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));

            filter.filter(exchange, chain).block();
        }

        assertEquals(401, exchange.getResponse().getStatusCode().value());
    }

    @Test
    void anonymousRoleUrlPassesWithAnonymousHeader() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/open/notify");
        when(authProperties.getWhileIp()).thenReturn(List.of());
        when(authProperties.getSkipUrl()).thenReturn(List.of());
        when(roleClient.queryUrlByRole(RoleConstant.ANONYMOUS_ID, "c1"))
                .thenReturn(Mono.just(List.of("/open/**")));
        when(roleClient.queryDataScopeByRoleAndMenu(eq(List.of(RoleConstant.ANONYMOUS_ID)), any(), eq("c1")))
                .thenReturn(Mono.just("{\"scope\":\"self\"}"));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(null);
            token.when(() -> TokenUtil.getClientCodeFromHeader(exchange.getRequest())).thenReturn("c1");
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));

            filter.filter(exchange, chain).block();
        }

        ServerWebExchange passed = passedExchange();
        assertEquals(RoleConstant.ANONYMOUS,
                passed.getRequest().getHeaders().getFirst(TokenConstant.PASS_HEADER_NAME));
        assertEquals("{\"scope\":\"self\"}",
                passed.getRequest().getHeaders().getFirst(TokenConstant.DATA_SCOPE_NAME));
    }

    @Test
    void missingClientCodeFallsBackToUnauthorizedInsteadOfThrowing() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/calling/seat");
        when(authProperties.getWhileIp()).thenReturn(List.of());
        when(authProperties.getSkipUrl()).thenReturn(List.of());

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(null);
            // 未携带客户端头时 getClientCodeFromHeader 抛 IllegalArgumentException
            token.when(() -> TokenUtil.getClientCodeFromHeader(exchange.getRequest()))
                    .thenThrow(new IllegalArgumentException("缺少 Authorization"));
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));

            filter.filter(exchange, chain).block();
        }

        // 不抛异常，按缺失令牌返回 401，而不是让框架包成 502
        assertEquals(401, exchange.getResponse().getStatusCode().value());
    }

    @Test
    void nonRootRoleWithoutPermissionReturns403() {
        MockServerWebExchange exchange = exchange("/" + ROUTE_ID + "/calling/seat");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(true);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);
        when(valueOps.get(TOKEN_URL_KEY + TOKEN)).thenReturn(List.of("/other/**"));

        Claims claims = mock(Claims.class);
        when(claims.get(eq("roleIds"), eq(List.class))).thenReturn(List.of(999L));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(claims);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));
            when(authProperties.getSkipUrl()).thenReturn(List.of());

            filter.filter(exchange, chain).block();
        }

        assertEquals(403, exchange.getResponse().getStatusCode().value());
    }

    /**
     * 内部服务间接口守卫（批 80/83）：非超管即使持有 /** 通配授权，命中 /feign/**、/log/save*Log 也必须 403；
     * 超管同路径放行。这里用单测钉住 AuthFilter#isAuth 的插入点，与 boot 侧 AuthFilterTest 对称。
     */
    @Test
    void nonRootTokenToInternalApiReturns403() {
        MockServerWebExchange exchange = exchangeOnRoute("itxinfei-callcenter-log",
                "/itxinfei-callcenter-log/log/saveLoginLog");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(true);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);
        // 租户角色的典型授权：通配 /**（TENANT_ALL_API），守卫必须在这之前拦下
        when(valueOps.get(TOKEN_URL_KEY + TOKEN)).thenReturn(List.of("/**"));

        Claims claims = mock(Claims.class);
        when(claims.get(eq("roleIds"), eq(List.class))).thenReturn(List.of(999L));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(claims);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));
            when(authProperties.getSkipUrl()).thenReturn(List.of());

            filter.filter(exchange, chain).block();
        }

        assertEquals(403, exchange.getResponse().getStatusCode().value());
        verify(chain, org.mockito.Mockito.never()).filter(any(ServerWebExchange.class));
    }

    @Test
    void nonRootTokenToFeignApiReturns403() {
        MockServerWebExchange exchange = exchangeOnRoute("itxinfei-callcenter-resource",
                "/itxinfei-callcenter-resource/feign/resource/file/getFileDetail");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(true);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);
        when(valueOps.get(TOKEN_URL_KEY + TOKEN)).thenReturn(List.of("/**"));

        Claims claims = mock(Claims.class);
        when(claims.get(eq("roleIds"), eq(List.class))).thenReturn(List.of(999L));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(claims);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));
            when(authProperties.getSkipUrl()).thenReturn(List.of());

            filter.filter(exchange, chain).block();
        }

        assertEquals(403, exchange.getResponse().getStatusCode().value());
    }

    @Test
    void rootTokenToInternalApiPasses() {
        MockServerWebExchange exchange = exchangeOnRoute("itxinfei-callcenter-log",
                "/itxinfei-callcenter-log/log/saveLoginLog");
        when(redisService.exist(TOKEN_URL_KEY + TOKEN)).thenReturn(true);
        ValueOperations<String, Object> valueOps = mock(ValueOperations.class);
        when(redisService.valueOps()).thenReturn(valueOps);

        Claims claims = mock(Claims.class);
        when(claims.get(eq("roleIds"), eq(List.class))).thenReturn(List.of(RoleConstant.ROOT_ID));

        try (MockedStatic<TokenUtil> token = mockStatic(TokenUtil.class);
             MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ExculdesUrl> exculdes = mockStatic(ExculdesUrl.class)) {
            token.when(() -> TokenUtil.getToken(exchange.getRequest())).thenReturn(TOKEN);
            jwt.when(() -> JwtUtil.parseJwt(TOKEN)).thenReturn(claims);
            exculdes.when(ExculdesUrl::getExculudesUrl).thenReturn(List.of("/auth/**"));
            when(authProperties.getSkipUrl()).thenReturn(List.of());

            filter.filter(exchange, chain).block();
        }

        // ROOT_ID 在内部接口判定之前放行（平台超级管理员仍可经网关调内部接口）
        verify(chain).filter(any(ServerWebExchange.class));
    }
}
