package com.itxinfei.callcenter.auth.auth.granter;

import com.itxinfei.callcenter.platform.exception.throwable.BusinessException;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.auth.auth.AuthUserInfo;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.auth.utils.TokenUtil;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import com.itxinfei.callcenter.user.api.dto.ValidatePasswordDTO;
import com.itxinfei.callcenter.user.api.feign.UserClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SEC-09 登录防刷：{@link PasswordTokenGranter} 账号级失败计数行为单测。
 *
 * <p>覆盖：达阈值拦截并要求改用验证码、未达阈值失败计数与窗口 TTL、登录成功清零、
 * 已走验证码通道不再拦截（防止 captcha 通道自调用死锁）、threshold<=0 视为关闭。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class PasswordTokenGranterTest {

    private static final String ACCOUNT = "admin";
    private static final String TENANT = "000000";
    private static final String FAIL_KEY = "login:fail:" + TENANT + ":" + ACCOUNT;

    @Mock
    private UserClient userClient;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private PasswordTokenGranter granter;

    @BeforeEach
    void setUp() {
        granter = new PasswordTokenGranter(userClient, stringRedisTemplate);
        ReflectionTestUtils.setField(granter, "loginFailThreshold", 5);
        ReflectionTestUtils.setField(granter, "loginFailWindowMinutes", 15L);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
    }

    private TokenParameter passwordParam() {
        TokenParameter param = new TokenParameter();
        param.setTenantCode(TENANT);
        param.setLoginId(ACCOUNT);
        param.setPassWord("wrong-pass");
        param.setGrantType(PasswordTokenGranter.GRANT_TYPE);
        return param;
    }

    @Test
    void 达到失败阈值时拦截并要求改用验证码() {
        when(valueOps.get(FAIL_KEY)).thenReturn("5");

        BusinessException ex = assertThrows(BusinessException.class, () -> granter.grant(passwordParam()));

        assertEquals(TokenUtil.LOGIN_RETRY_LIMIT, ex.getMessage());
        // 拦截发生在密码校验之前，不应再打用户服务
        verify(userClient, never()).validatePassword(any(ValidatePasswordDTO.class));
    }

    @Test
    void 未达阈值时密码错误会计数并设窗口() {
        when(valueOps.get(FAIL_KEY)).thenReturn(null);
        when(valueOps.increment(FAIL_KEY, 1L)).thenReturn(1L);
        when(userClient.validatePassword(any(ValidatePasswordDTO.class))).thenReturn(R.data(false));

        assertNull(granter.grant(passwordParam()));

        verify(valueOps).increment(FAIL_KEY, 1L);
        verify(stringRedisTemplate).expire(FAIL_KEY, 15L, TimeUnit.MINUTES);
    }

    @Test
    void 登录成功清零失败计数() {
        when(valueOps.get(FAIL_KEY)).thenReturn("3");
        // 走本地 AuthUserInfo 分支，避开 UserCache 的静态 Spring 依赖
        CoreUserDTO user = new CoreUserDTO();
        user.setId(1L);
        ReflectionTestUtils.setField(granter, "authUserInfo", new LocalAuthUserInfo(user));

        assertEquals(user, granter.grant(passwordParam()));
        verify(stringRedisTemplate).delete(FAIL_KEY);
    }

    @Test
    void 已走验证码通道不再被阈值拦截() {
        when(valueOps.increment(FAIL_KEY, 1L)).thenReturn(10L);
        when(userClient.validatePassword(any(ValidatePasswordDTO.class))).thenReturn(R.data(false));

        TokenParameter param = passwordParam();
        param.setCaptchaKey("captcha-key");
        param.setCaptchaCode("abcd");

        assertDoesNotThrow(() -> granter.grant(param));
        verify(userClient).validatePassword(any(ValidatePasswordDTO.class));
    }

    @Test
    void 阈值为零时功能关闭() {
        ReflectionTestUtils.setField(granter, "loginFailThreshold", 0);
        when(userClient.validatePassword(any(ValidatePasswordDTO.class))).thenReturn(R.data(false));

        assertDoesNotThrow(() -> granter.grant(passwordParam()));
        // 关闭时不应再自增计数
        verify(valueOps, never()).increment(eq(FAIL_KEY), eq(1L));
    }

    /** 仅实现密码登录分支的本地授权信息，避开 UserCache 的静态 Spring 依赖 */
    private static final class LocalAuthUserInfo implements AuthUserInfo {

        private final CoreUserDTO user;

        private LocalAuthUserInfo(CoreUserDTO user) {
            this.user = user;
        }

        @Override
        public CoreUserDTO getPasswordUserInfo(TokenParameter tokenParameter) {
            return user;
        }

        @Override
        public CoreUserDTO getCaptchaUserInfo(TokenParameter tokenParameter) {
            return null;
        }

        @Override
        public CoreUserDTO getOtherCodeUserInfo(TokenParameter tokenParameter) {
            return null;
        }

        @Override
        public CoreUserDTO getRefreshUserInfo(String userType, Long userId) {
            return null;
        }

        @Override
        public CoreUserDTO getPhoneUserInfo(TokenParameter tokenParameter) {
            return null;
        }
    }
}
