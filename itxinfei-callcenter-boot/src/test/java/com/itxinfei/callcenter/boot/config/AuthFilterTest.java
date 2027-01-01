package com.itxinfei.callcenter.boot.config;

import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.system.service.role.CoreDataScopeService;
import com.itxinfei.callcenter.system.service.role.CoreFunctionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_DATA_SCOPE_KEY;
import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_URL_KEY;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.DEV_CODE;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.HEADER_MENU;
import static com.itxinfei.callcenter.platform.constants.TokenConstant.DATA_SCOPE_NAME;
import static com.itxinfei.callcenter.platform.constants.TokenConstant.PASS_HEADER_NAME;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link AuthFilter} 的鉴权分支口径（BOOT 单体模式）：
 * <ul>
 *   <li>dev-bypass 显式开启且环境为 dev 时直接放行，但客户端伪造的信任头已被剥离</li>
 *   <li>白名单 URL 放行，同样先剥离信任头</li>
 *   <li>令牌在 Redis 已失效 → 401 不放行</li>
 *   <li>超管令牌放行，且请求被包装带上数据权限头</li>
 *   <li>无令牌：IP 白名单放行 / 匿名角色命中放行 / 其余 401</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthFilterTest {

    @Mock
    private RedisService redisUtil;
    @Mock
    private AuthProperties authProperties;
    @Mock
    private CallcenterProperties callcenterProperties;
    @Mock
    private CoreDataScopeService dataScopeService;
    @Mock
    private CoreFunctionService coreFunctionService;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;
    @Mock
    private FilterChain chain;
    @Mock
    private org.springframework.data.redis.core.ValueOperations<String, Object> valueOps;

    private AuthFilter filter;

    @BeforeEach
    void setUp() {
        filter = new AuthFilter(redisUtil, authProperties, callcenterProperties, dataScopeService, coreFunctionService);
        when(request.getServletPath()).thenReturn("/calling/seat");
    }

    @Test
    void devBypassInDevEnvPassesDirectly() throws Exception {
        ReflectionTestUtils.setField(filter, "devBypass", true);
        ReflectionTestUtils.setField(filter, "isLogin", false);
        when(callcenterProperties.getEnv()).thenReturn(DEV_CODE);

        filter.doFilter(request, response, chain);

        // 直接放行；请求被包装用于剥离客户端自带的 pass/data-scope，伪造值不得直达下游
        verify(chain).doFilter(argThat(AuthFilterTest::strippedOfTrustedHeaders), eq(response));
        verify(response, never()).setStatus(any(Integer.class));
    }

    private static boolean strippedOfTrustedHeaders(Object request) {
        if (!(request instanceof HttpServletRequest servletRequest)) {
            return false;
        }
        return servletRequest.getHeader(PASS_HEADER_NAME) == null
                && servletRequest.getHeader(DATA_SCOPE_NAME) == null;
    }

    @Test
    void skipUrlPassesWithoutToken() throws Exception {
        when(request.getServletPath()).thenReturn("/custom/open");
        when(authProperties.getSkipUrl()).thenReturn(List.of("/custom/**"));

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn(null);

            filter.doFilter(request, response, chain);
        }

        verify(chain).doFilter(argThat(AuthFilterTest::strippedOfTrustedHeaders), eq(response));
    }

    @Test
    void expiredTokenReturns401AndStops() throws Exception {
        when(redisUtil.exist(TOKEN_URL_KEY + "t1")).thenReturn(false);

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<WebUtil> web = mockStatic(WebUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn("t1");

            filter.doFilter(request, response, chain);
        }

        verify(response).setStatus(HttpStatus.UNAUTHORIZED.value());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void rootRoleTokenPassesWithDataScopeHeader() throws Exception {
        when(redisUtil.exist(TOKEN_URL_KEY + "t1")).thenReturn(true);
        when(redisUtil.valueOps()).thenReturn(valueOps);
        when(valueOps.get(TOKEN_URL_KEY + "t1")).thenReturn(List.of("/**"));
        when(valueOps.get(TOKEN_DATA_SCOPE_KEY + "t1")).thenReturn(null);
        UserInfo user = mock(UserInfo.class);

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn("t1");
            shield.when(() -> ShieldUtil.getUser(any(HttpServletRequest.class))).thenReturn(user);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(RoleConstant.ROOT_ID));

            filter.doFilter(request, response, chain);
        }

        // 放行时请求必须被 MutableHttpServletRequest 包装（带 pass / data-scope 头）
        verify(chain).doFilter(argThat(r -> r instanceof MutableHttpServletRequest), eq(response));
    }

    @Test
    void ipWhitelistPassesWithoutToken() throws Exception {
        when(authProperties.getWhileIp()).thenReturn(List.of("10.1.1.1"));
        // AuthFilter 只认对端真实地址，不用可伪造的 X-Forwarded-For
        when(request.getRemoteAddr()).thenReturn("10.1.1.1");

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn(null);

            filter.doFilter(request, response, chain);
        }

        verify(chain).doFilter(argThat(r -> r instanceof MutableHttpServletRequest), eq(response));
    }

    @Test
    void anonymousUrlPassesForAnonymousRole() throws Exception {
        // 不能走 /auth/**（内置排除清单会提前放行，测不到匿名角色逻辑）
        when(request.getServletPath()).thenReturn("/open/notify");
        when(authProperties.getWhileIp()).thenReturn(List.of());
        when(coreFunctionService.getUrlsByRoleIds(eq(List.of(RoleConstant.ANONYMOUS_ID)), eq("c1")))
                .thenReturn(List.of("/open/**"));
        when(request.getHeader(HEADER_MENU)).thenReturn(null);

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn(null);
            shield.when(ShieldUtil::getClientCodeFromHeader).thenReturn("c1");
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(999L));

            filter.doFilter(request, response, chain);
        }

        verify(chain).doFilter(argThat(r -> r instanceof MutableHttpServletRequest), eq(response));
    }

    @Test
    void noTokenAndNoMatchReturns401() throws Exception {
        when(authProperties.getWhileIp()).thenReturn(List.of());
        when(coreFunctionService.getUrlsByRoleIds(eq(List.of(RoleConstant.ANONYMOUS_ID)), eq("c1")))
                .thenReturn(List.of("/other/**"));

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class);
             MockedStatic<WebUtil> web = mockStatic(WebUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn(null);
            shield.when(ShieldUtil::getClientCodeFromHeader).thenReturn("c1");
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(999L));

            filter.doFilter(request, response, chain);
        }

        verify(response).setStatus(HttpStatus.UNAUTHORIZED.value());
        verify(chain, never()).doFilter(any(), any());
    }

    /**
     * 内部服务间接口守卫（批 80/83）：非超管即使持 /** 通配授权，命中 /feign/**、/log/save*Log 也必须 403。
     * BOOT 侧会先剥掉 /itxinfei-callcenter-<service>/ 前缀再判守卫，这里与网关侧 AuthFilterTest 对称。
     */
    @Test
    void nonRootTokenToInternalApiReturns403() throws Exception {
        when(request.getServletPath()).thenReturn("/itxinfei-callcenter-log/log/saveLoginLog");
        when(redisUtil.exist(TOKEN_URL_KEY + "t1")).thenReturn(true);
        when(redisUtil.valueOps()).thenReturn(valueOps);
        // 租户角色的典型授权：通配 /**，守卫必须在这之前拦下
        when(valueOps.get(TOKEN_URL_KEY + "t1")).thenReturn(List.of("/**"));
        UserInfo user = mock(UserInfo.class);

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class);
             MockedStatic<WebUtil> web = mockStatic(WebUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn("t1");
            shield.when(() -> ShieldUtil.getUser(any(HttpServletRequest.class))).thenReturn(user);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(999L));

            filter.doFilter(request, response, chain);
        }

        verify(response).setStatus(HttpStatus.FORBIDDEN.value());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void nonRootTokenToFeignApiReturns403() throws Exception {
        when(request.getServletPath())
                .thenReturn("/itxinfei-callcenter-resource/feign/resource/file/getFileDetail");
        when(redisUtil.exist(TOKEN_URL_KEY + "t1")).thenReturn(true);
        when(redisUtil.valueOps()).thenReturn(valueOps);
        when(valueOps.get(TOKEN_URL_KEY + "t1")).thenReturn(List.of("/**"));
        UserInfo user = mock(UserInfo.class);

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class);
             MockedStatic<WebUtil> web = mockStatic(WebUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn("t1");
            shield.when(() -> ShieldUtil.getUser(any(HttpServletRequest.class))).thenReturn(user);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(999L));

            filter.doFilter(request, response, chain);
        }

        verify(response).setStatus(HttpStatus.FORBIDDEN.value());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void rootTokenToInternalApiPasses() throws Exception {
        when(request.getServletPath()).thenReturn("/itxinfei-callcenter-log/log/saveLoginLog");
        when(redisUtil.exist(TOKEN_URL_KEY + "t1")).thenReturn(true);
        when(redisUtil.valueOps()).thenReturn(valueOps);
        when(valueOps.get(TOKEN_DATA_SCOPE_KEY + "t1")).thenReturn(null);
        UserInfo user = mock(UserInfo.class);

        try (MockedStatic<JwtUtil> jwt = mockStatic(JwtUtil.class);
             MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(any())).thenReturn("t1");
            shield.when(() -> ShieldUtil.getUser(any(HttpServletRequest.class))).thenReturn(user);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(RoleConstant.ROOT_ID));

            filter.doFilter(request, response, chain);
        }

        // ROOT_ID 在内部接口判定之前放行（平台超级管理员仍可经 BOOT 调内部接口）
        verify(chain).doFilter(argThat(r -> r instanceof MutableHttpServletRequest), eq(response));
    }
}
