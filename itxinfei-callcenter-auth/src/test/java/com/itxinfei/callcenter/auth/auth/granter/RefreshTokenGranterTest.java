package com.itxinfei.callcenter.auth.auth.granter;

import com.itxinfei.callcenter.auth.auth.AuthUserInfo;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.auth.utils.TokenUtil;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.auth.utils.JwtSecrets;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import org.springframework.data.redis.core.ValueOperations;
import com.itxinfei.callcenter.platform.util.ChainMap;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * refresh token 的服务端登记校验：退出/改密/被新登录覆盖后，旧 refresh 必须被拒绝，不再无限续期。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RefreshTokenGranterTest {

    private static final long USER_ID = 7L;
    private static final String CLIENT_CODE = "web";

    @Mock
    private RedisService redisService;
    @Mock
    private ValueOperations<String, Object> valueOps;
    @Mock
    private AuthUserInfo authUserInfo;

    private RefreshTokenGranter granter;

    @BeforeAll
    static void initJwtSecret() {
        JwtSecrets.init("itxinfei-callcenter-unit-test-jwt-secret-0123456789");
    }

    @BeforeEach
    void setUp() throws Exception {
        granter = new RefreshTokenGranter();
        inject(granter, "redisService", redisService);
        inject(granter, "authUserInfo", authUserInfo);
        when(redisService.valueOps()).thenReturn(valueOps);
    }

    private static void inject(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private String issueRefreshToken(long userId) {
        return JwtUtil.createJwt(ChainMap.<String, Object>create()
                .put(TokenConstant.TOKEN_TYPE, TokenConstant.REFRESH_TOKEN)
                .put(TokenConstant.USER_ID, userId)
                .put(TokenConstant.CLIENT_CODE, CLIENT_CODE).build(), 3600L);
    }

    private TokenParameter parameter(String refreshToken) {
        TokenParameter parameter = new TokenParameter();
        parameter.setGrantType(RefreshTokenGranter.GRANT_TYPE);
        parameter.setRefreshToken(refreshToken);
        parameter.setUserType("web");
        return parameter;
    }

    @Test
    void grant_registeredRefreshTokenReturnsUser() {
        String refreshToken = issueRefreshToken(USER_ID);
        when(valueOps.get(CacheNames.TOKEN_REFRESH_KEY + USER_ID)).thenReturn(refreshToken);
        CoreUserDTO expected = new CoreUserDTO();
        expected.setId(USER_ID);
        when(authUserInfo.getRefreshUserInfo("web", USER_ID)).thenReturn(expected);

        assertEquals(USER_ID, granter.grant(parameter(refreshToken)).getId());
        verify(valueOps).get(CacheNames.TOKEN_REFRESH_KEY + USER_ID);
    }

    @Test
    void grant_withoutServerRegistrationIsRejected() {
        String refreshToken = issueRefreshToken(USER_ID);
        when(valueOps.get(anyString())).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> granter.grant(parameter(refreshToken)));
        assertEquals(TokenUtil.TOKEN_EXPIRED, ex.getMessage());
    }

    @Test
    void grant_overwrittenByNewLoginIsRejected() {
        // 旧令牌仍在有效期内，但服务端登记已被新登录覆盖
        String stale = issueRefreshToken(USER_ID);
        when(valueOps.get(CacheNames.TOKEN_REFRESH_KEY + USER_ID)).thenReturn("new-refresh-token");

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> granter.grant(parameter(stale)));
        assertEquals(TokenUtil.TOKEN_EXPIRED, ex.getMessage());
    }
}
