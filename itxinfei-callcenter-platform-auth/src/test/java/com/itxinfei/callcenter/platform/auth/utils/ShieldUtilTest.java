package com.itxinfei.callcenter.platform.auth.utils;

import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.auth.utils.constant.SecureConstant;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.util.WebUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

/**
 * {@link ShieldUtil} 口径：
 * <ul>
 *   <li>无登录态时 getUserRole 回落匿名角色，getUserIdThrow 抛「用户未登录」</li>
 *   <li>匿名来源的租户编码走 header 取值，非法格式按空处理</li>
 *   <li>Claims → UserInfo 的字段映射</li>
 *   <li>客户端 Basic 头解析与异常</li>
 * </ul>
 */
class ShieldUtilTest {

    @BeforeAll
    static void initJwtSecret() {
        // 同 JwtUtilTest：单测自带一次性本地密钥，不依赖外部环境变量
        JwtSecrets.init("itxinfei-callcenter-unit-test-jwt-secret-0123456789");
    }

    private static String basicHeader(String plain) {
        return "Basic " + Base64.getEncoder().encodeToString(plain.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void noLoginFallsBackToAnonymousRole() {
        try (var ignored = mockStatic(JwtUtil.class); var web = mockStatic(WebUtil.class)) {
            web.when(WebUtil::getRequest).thenReturn(null);
            ignored.when(() -> JwtUtil.getToken(null)).thenReturn(null);

            assertEquals(List.of(RoleConstant.ANONYMOUS_ID), ShieldUtil.getUserRole());
        }
    }

    @Test
    void getUserIdThrowWithoutLoginThrows() {
        try (var ignored = mockStatic(JwtUtil.class); var web = mockStatic(WebUtil.class)) {
            web.when(WebUtil::getRequest).thenReturn(null);
            ignored.when(() -> JwtUtil.getToken(null)).thenReturn(null);

            RuntimeException ex = assertThrows(RuntimeException.class, ShieldUtil::getUserIdThrow);
            assertEquals("用户未登录", ex.getMessage());
        }
    }

    @Test
    void anonymousTenantCodeComesFromHeader() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameter("tenantCode")).thenReturn(null);
        when(request.getHeader(CallcenterConstants.HEADER_TENANT)).thenReturn("000001");

        try (var jwt = mockStatic(JwtUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(request)).thenReturn(null);
            jwt.when(() -> JwtUtil.parseJwt(null)).thenReturn(null);

            assertEquals("000001", ShieldUtil.getTenantCode(request));
        }
    }

    @Test
    void malformedAnonymousTenantCodeIsIgnored() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameter("tenantCode")).thenReturn(null);
        // 含分号/空格的注入形态必须被格式约束挡下
        when(request.getHeader(CallcenterConstants.HEADER_TENANT)).thenReturn("000001; DROP");

        try (var jwt = mockStatic(JwtUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(request)).thenReturn(null);
            jwt.when(() -> JwtUtil.parseJwt(null)).thenReturn(null);

            assertEquals("", ShieldUtil.getTenantCode(request));
        }
    }

    @Test
    void nullRequestTenantCodeIsEmpty() {
        assertEquals("", ShieldUtil.getTenantCode(null));
    }

    @Test
    void claimsMapToUserInfo() {
        String token = JwtUtil.createJwt(Map.of(
                "id", 7L,
                "loginId", "agent01",
                "tenantCode", "000001"), 600);
        Claims claims = JwtUtil.parseJwt(token);

        UserInfo user = ShieldUtil.getUser(claims);

        assertEquals(7L, user.getUserId());
        assertEquals("agent01", user.getLoginId());
        assertEquals("000001", user.getTenantCode());
    }

    @Test
    void getClientInfoDecodesBasicHeader() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader(SecureConstant.BASIC_HEADER_KEY)).thenReturn(basicHeader("admin:SCewmm"));

        try (var web = mockStatic(WebUtil.class)) {
            web.when(WebUtil::getRequest).thenReturn(request);

            assertArrayEquals(new String[]{"admin", "SCewmm"}, ShieldUtil.getClientInfo());
            assertEquals("admin", ShieldUtil.getClientCodeFromHeader());
            assertEquals("SCewmm", ShieldUtil.getClientSecretFromHeader());
        }
    }

    @Test
    void extractClientRejectsTokenWithoutSeparator() {
        assertThrows(IllegalArgumentException.class,
                () -> ShieldUtil.extractClient(Base64.getEncoder()
                        .encodeToString("noseparator".getBytes(StandardCharsets.UTF_8))));
    }

    /** 同一请求内 Claims 只验签一次：isRoot/getUserRole/getTenantCode 等多处读取共用缓存 */
    @Test
    void claimsCachedWithinRequestSoJwtParsedOnce() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Claims claims = mock(Claims.class);

        try (var jwt = mockStatic(JwtUtil.class)) {
            jwt.when(() -> JwtUtil.getToken(request)).thenReturn("t1");
            jwt.when(() -> JwtUtil.parseJwt("t1")).thenReturn(claims);

            assertSame(claims, ShieldUtil.getClaims(request));
            assertSame(claims, ShieldUtil.getClaims(request));

            jwt.verify(() -> JwtUtil.parseJwt("t1"), times(1));
        }
    }
}
