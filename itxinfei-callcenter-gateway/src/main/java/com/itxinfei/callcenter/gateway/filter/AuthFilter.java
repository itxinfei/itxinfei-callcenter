package com.itxinfei.callcenter.gateway.filter;

import cn.hutool.core.collection.ListUtil;
import com.alibaba.fastjson2.JSON;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.guard.InternalApiGuard;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.util.ChainMap;
import com.itxinfei.callcenter.platform.util.CollectionUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.gateway.gateway.utils.ExculdesUrl;
import com.itxinfei.callcenter.gateway.gateway.utils.TokenUtil;
import com.itxinfei.callcenter.gateway.gateway.service.RoleService;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant.*;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.HEADER_MENU;

/**
 * 鉴权
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@Slf4j
@RefreshScope
@AllArgsConstructor
@EnableConfigurationProperties({AuthProperties.class})
public class AuthFilter implements GlobalFilter, Ordered {

    private final RedisService redisService;
    private final RoleService roleClient;
    private final ObjectMapper objectMapper;
    private final AuthProperties authProperties;
    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    /**
     * 匿名角色 URL 名单本地缓存（按 clientCode）。原先对每次请求新建的 Mono 调 {@code .cache(5min)} 无效——
     * 缓存只对同一 Mono 实例的重复订阅生效，而该方法每次返回新实例，等于每请求一次 RPC。
     * 这里缓存「可重放的 Mono」：首次加载后 5 分钟内同 clientCode 直接复用结果；加载失败即作废，下次重新拉取。
     */
    private final Cache<String, Mono<List<String>>> anonymousUrlCache = Caffeine.newBuilder()
            .maximumSize(256)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        Route route = (Route) exchange.getAttributes().get(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String path = exchange.getRequest().getURI().getPath();
        // 无路由匹配时（如错误/actuator 直连）route 可能为 null，不能直接取 id
        String routeId = route == null ? null : route.getId();
        String currentPath = Fc.isNotBlank(routeId) && path.startsWith(StringPool.SLASH + routeId) ?
                path.replace(StringPool.SLASH + routeId, StringPool.EMPTY) :
                path;

        String token = TokenUtil.getToken(exchange.getRequest());
        if (Fc.isNotBlank(token)) {

            // 先判白名单再验令牌：公开地址即使带着失效/畸形令牌也照常放行，不被 401 拦死
            boolean skip = isSkip(currentPath);
            if (!skip) {
                if (!redisService.exist(CacheNames.TOKEN_URL_KEY + token)){
                    return proxyAuthenticationRequired(exchange.getResponse(), "令牌已过期，请重新登录");
                }

                Claims claims = JwtUtil.parseJwt(token);
                if (Fc.isNull(claims) || !isAuth(claims, token, currentPath)) {
                    return unAuth(exchange.getResponse(), "请求未授权");
                }
            }

            Object dataAuth = redisService.valueOps().get(CacheNames.TOKEN_DATA_SCOPE_KEY + token);
            Map<String,List> map = Fc.isNull(dataAuth) ? ChainMap.<String,List>create().build() : (Map<String, List>) dataAuth;
            return chain.filter(addHeader(exchange, StringPool.EMPTY, JSON.toJSONString(map.getOrDefault(exchange.getRequest().getHeaders().getFirst(HEADER_MENU),ListUtil.empty()))));
        } else {
            //白名单：只认对端真实地址；不能取 X-Forwarded-For/X-Real-IP 等可伪造头，否则配了白名单等于公网后门
            InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
            String ip = remote == null ? null : remote.getHostString();
            if (ip != null && Fc.contains(authProperties.getWhileIp(),ip)){
                return chain.filter(addHeader(exchange,ip,StringPool.EMPTY));
            }

            return getIsAnonymous(currentPath, exchange.getRequest())
                    .flatMap(isAnonymous -> {
                        if (isAnonymous) {

                            if (ExculdesUrl.getExculudesUrl().stream().anyMatch(pattern -> antPathMatcher.match(pattern, currentPath))) {
                                return chain.filter(addHeader(exchange, ANONYMOUS, StringPool.EMPTY));
                            }

                            return roleClient.queryDataScopeByRoleAndMenu(Collections.singletonList(ANONYMOUS_ID),
                                            exchange.getRequest().getHeaders().getFirst(HEADER_MENU),
                                            TokenUtil.getClientCodeFromHeader(exchange.getRequest()))
                                    .flatMap(dataAuth -> chain.filter(addHeader(exchange, ANONYMOUS, dataAuth)));
                        } else {
                            return proxyAuthenticationRequired(exchange.getResponse(), "缺失令牌，鉴权失败");
                        }
                    });
        }
    }

    /**
     * 是否拥有权限
     * itxinfei（心飞为你飞）
     * @param token TOKEN
     * @param currentPath 请求地址
     * @return boolean
     **/
    private boolean isAuth(Claims claims, String token,String currentPath){
        List<Long> roleIds = claims.get("roleIds",List.class);
        if (Fc.isNotEmpty(roleIds) && CollectionUtil.containsValue(roleIds, ROOT_ID)){
            return true;
        }

        // 内部服务间接口（@FeignClient 暴露 + /log/save*Log）只放行平台超级管理员；
        // 租户角色常持 /** 通配授权，不拦即可跨租户调用内部接口（批 79 实测：租户令牌可下载任意录音）
        if (InternalApiGuard.isInternal(currentPath)) {
            return false;
        }
        Object o = redisService.valueOps().get(CacheNames.TOKEN_URL_KEY + token);
        List<String> listUrl = Fc.isNull(o)? ListUtil.empty() :(List<String>) o;
        return listUrl.stream().anyMatch(pattern -> antPathMatcher.match(pattern, currentPath));
    }

    /**
     * 是否不过滤权限
     * itxinfei（心飞为你飞）
     * @param path 请求地址
     * @return boolean
     **/
    private boolean isSkip(String path) {
        return ExculdesUrl.getExculudesUrl().stream().anyMatch(pattern -> antPathMatcher.match(pattern, path))
                || authProperties.getSkipUrl().stream().anyMatch(pattern -> antPathMatcher.match(pattern, path));
    }

    private Mono<Boolean> getIsAnonymous(String currentPath, ServerHttpRequest request){

        if (isSkip(currentPath)){
            return Mono.just(true);
        }

        String clientCode;
        try {
            clientCode = TokenUtil.getClientCodeFromHeader(request);
        } catch (IllegalArgumentException e) {
            // 未携带客户端信息时不进入匿名接口匹配，直接按缺失令牌处理，避免异常被网关包装成 502
            log.debug("请求未携带客户端信息，跳过匿名接口匹配: {}", e.getMessage());
            return Mono.just(false);
        }

        //获取匿名用户的权限
        Mono<List<String>> anonymousUrls = anonymousUrlCache.get(clientCode,
                k -> roleClient.queryUrlByRole(ANONYMOUS_ID, k)
                        .doOnError(e -> anonymousUrlCache.invalidate(k))
                        .cache());
        return anonymousUrls
                .flatMapIterable(Function.identity())
                .any(pattern -> antPathMatcher.match(pattern, currentPath))
                .defaultIfEmpty(false);
    }

    private ServerWebExchange addHeader(ServerWebExchange exchange,String otherAuth, String dataScope) {
        // mutate().header 是追加语义：客户端自带的 pass/data-scope 会排在服务端值之前被下游读到，必须先移除再写
        ServerHttpRequest host = exchange.getRequest().mutate()
                .headers(headers -> headers.remove(TokenConstant.PASS_HEADER_NAME))
                .headers(headers -> headers.remove(TokenConstant.DATA_SCOPE_NAME))
                .header(TokenConstant.PASS_HEADER_NAME,otherAuth)
                .header(TokenConstant.DATA_SCOPE_NAME,dataScope)
                .build();
        //将现在的request 变成 change对象
        return exchange.mutate().request(host).build();
    }

    private Mono<Void> proxyAuthenticationRequired(ServerHttpResponse resp, String msg) {
        String result = "";
        try {
            // body code 与 HTTP 状态码保持同一口径（401=未认证）；原 407 是 PROXY_AUTHENTICATION_REQUIRED，语义不符且前端只按 401 判定
            result = objectMapper.writeValueAsString(response(HttpStatus.UNAUTHORIZED.value(), msg));
        } catch (JacksonException e) {
            log.error(e.getMessage(), e);
        }
        return sendMesg(HttpStatus.UNAUTHORIZED, resp,result);
    }

    private Mono<Void> unAuth(ServerHttpResponse resp, String msg) {
        String result = "";
        try {
            result = objectMapper.writeValueAsString(response(HttpStatus.FORBIDDEN.value(),msg));
        } catch (JacksonException e) {
            log.error(e.getMessage(), e);
        }
        return sendMesg(HttpStatus.FORBIDDEN, resp,result);
    }

    private Mono<Void> sendMesg(HttpStatus status, ServerHttpResponse resp, String result) {
        resp.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        resp.setStatusCode(status);
        DataBuffer buffer = resp.bufferFactory().wrap(result.getBytes(StandardCharsets.UTF_8));
        return resp.writeWith(Flux.just(buffer));
    }

    /**
     * 构建返回的JSON数据格式
     * @param status  状态码
     * @param message 信息
     * @return
     */
    public static Map<String, Object> response(int status, String message) {
        return ChainMap.<String, Object>create().put("code", status).put("message", message).put("status", false).build();
    }

    @Override
    public int getOrder() {
        return 888;
    }
}
