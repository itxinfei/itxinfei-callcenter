package com.itxinfei.callcenter.auth.controller;

import com.itxinfei.callcenter.auth.auth.TokenGranterBuilder;
import com.itxinfei.callcenter.common.constants.ParamsConstants;
import com.itxinfei.callcenter.platform.dbs.tenant.CallcenterTenantProperties;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.redis.wrapper.ValueOperationsWrapper;
import com.itxinfei.callcenter.platform.util.support.mail.MailHelper;
import com.itxinfei.callcenter.resource.api.feign.SmsClient;
import com.itxinfei.callcenter.system.api.cache.param.ParamCache;
import com.itxinfei.callcenter.system.api.feign.ParamsClient;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import com.itxinfei.callcenter.user.api.feign.UserClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.ValueOperations;

import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AuthController} 忘记密码链路：token 只走邮件、响应不回显、失败计数与 5 次作废、成功即失效。
 * <p>
 * 覆盖 2026-12-08 ZCode 安全批次（重置凭证 token 化 + 防重放）的行为契约，防止后续改动把防线改回去。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthControllerTest {

    private static final String SWITCH_KEY = ParamsConstants.IS_FORGET_PASSWORD;
    private static final long USER_ID = 9L;

    @Mock
    private RedisService redisService;
    @Mock
    private CallcenterTenantProperties tenantProperties;
    @Mock
    private TokenGranterBuilder granterBuilder;
    @Mock
    private UserClient userClient;
    @Mock
    private SmsClient smsClient;
    @Mock
    private MailHelper mailHelper;
    @Mock
    private ValueOperations<String, Object> valueOps;
    @Mock
    private ValueOperationsWrapper<String> typedOps;
    @Mock
    private com.itxinfei.callcenter.auth.audit.LoginAuditRecorder loginAuditRecorder;

    private AuthController controller;

    @BeforeEach
    void setUp() {
        controller = new AuthController(redisService, tenantProperties, granterBuilder, userClient, smsClient, mailHelper, loginAuditRecorder);
    }

    /**
     * ParamCache 静态块会走 hutool SpringUtil.getBean：该类把 beanFactory 存在静态字段里，
     * mockStatic 拦不住继承的静态方法，这里直接反射注入 mock factory。
     */
    private void springStub() {
        try {
            ConfigurableListableBeanFactory factory = org.mockito.Mockito.mock(ConfigurableListableBeanFactory.class);
            when(factory.getBean(ParamsClient.class)).thenReturn(org.mockito.Mockito.mock(ParamsClient.class));
            ApplicationContext context = org.mockito.Mockito.mock(ApplicationContext.class);
            Class<?> hutool = Class.forName("cn.hutool.extra.spring.SpringUtil");
            for (String fieldName : new String[]{"beanFactory", "applicationContext"}) {
                Field field = hutool.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(null, "beanFactory".equals(fieldName) ? factory : context);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("注入 hutool SpringUtil 失败", e);
        }
    }

    private MockedStatic<ParamCache> paramStub(boolean forgetEnabled) {
        MockedStatic<ParamCache> params = mockStatic(ParamCache.class);
        when(ParamCache.getBoolean(eq(SWITCH_KEY), anyBoolean())).thenReturn(forgetEnabled);
        return params;
    }

    // ---------- sendForgetPasswordLink ----------

    @Test
    void linkSendStoresTokenInRedisWithoutEchoingCredential() {
        CoreUserDTO user = new CoreUserDTO();
        user.setId(USER_ID);
        user.setNickName("张三");
        R<CoreUserDTO> found = R.data(user);

        springStub();
        try (MockedStatic<ParamCache> params = paramStub(true)) {
            when(userClient.queryUserByEmail(anyString(), anyString())).thenReturn(found);
            when(redisService.valueOps()).thenReturn(valueOps);

            R<?> result = controller.sendForgetPasswordLink("123@163.com", "https://itxinfei-callcenter.example.com", "000000");

            assertTrue(result.isStatus());
            assertNotNull(result.getData());
            // 响应只回昵称；ResetUserVO 结构上没有 token 字段，凭证只能从邮件链接走
            assertEquals("张三", ((com.itxinfei.callcenter.auth.vo.ResetUserVO) result.getData()).getNickName());
            verify(valueOps).set(eq("email:" + USER_ID), anyString(), eq(5L), eq(TimeUnit.MINUTES));
        }
    }

    @Test
    void linkSendRejectedWhenSwitchOff() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(false)) {
            R<?> result = controller.sendForgetPasswordLink("123@163.com", "https://itxinfei-callcenter.example.com", "000000");
            assertFalse(result.isStatus());
            verifyNoInteractions(mailHelper, redisService);
        }
    }

    @Test
    void linkSendReturnsNotFoundWhenEmailUnknown() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(true)) {
            when(userClient.queryUserByEmail(anyString(), anyString())).thenReturn(R.notFind("邮箱不存在"));
            // 频控只读一次 Redis，不因邮箱不存在而炸掉
            when(redisService.valueOps()).thenReturn(valueOps);

            R<?> result = controller.sendForgetPasswordLink("123@163.com", "https://itxinfei-callcenter.example.com", "000000");

            assertFalse(result.isStatus());
            // 邮箱不存在：既不发信，也不得写入重置 token / 频控键
            verifyNoInteractions(mailHelper);
            verify(valueOps, never()).set(anyString(), any(), anyLong(), any());
        }
    }

    // ---------- forgetPassword ----------

    @Test
    void resetFailsWhenSwitchOff() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(false)) {
            R<Boolean> result = controller.forgetPassword(USER_ID, "NewPass123!", "tok");
            assertFalse(result.isStatus());
            verifyNoInteractions(redisService, userClient);
        }
    }

    @Test
    void resetFailsWhenTokenMissingOrExpired() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(true)) {
            when(redisService.valueOps(String.class)).thenReturn(typedOps);
            when(typedOps.get("email:" + USER_ID)).thenReturn(null);

            CallcenterException ex = assertThrows(CallcenterException.class,
                    () -> controller.forgetPassword(USER_ID, "NewPass123!", "any-token"));
            assertTrue(ex.getMessage().contains("链接已过期"), "实际消息: " + ex.getMessage());
            verify(userClient, never()).updatePasswordById(anyLong(), anyString());
        }
    }

    @Test
    void resetSucceedsOnTokenMatchAndBurnsBothKeys() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(true)) {
            when(redisService.valueOps(String.class)).thenReturn(typedOps);
            when(typedOps.get("email:" + USER_ID)).thenReturn("real-token");
            when(userClient.updatePasswordById(USER_ID, "NewPass123!")).thenReturn(R.ok());

            R<Boolean> result = controller.forgetPassword(USER_ID, "NewPass123!", "real-token");

            assertTrue(result.isStatus());
            // 成功即失效：凭证与失败计数都删
            verify(redisService).delete("email:" + USER_ID);
            verify(redisService).delete("email:try:" + USER_ID);
            verify(userClient).updatePasswordById(USER_ID, "NewPass123!");
        }
    }

    @Test
    void mismatchBelowThresholdCountsWithoutBurningLink() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(true)) {
            when(redisService.valueOps(String.class)).thenReturn(typedOps);
            when(typedOps.get("email:" + USER_ID)).thenReturn("real-token");
            when(redisService.valueOps()).thenReturn(valueOps);
            when(valueOps.increment("email:try:" + USER_ID, 1L)).thenReturn(3L);
            when(redisService.expire("email:try:" + USER_ID, 5L, TimeUnit.MINUTES)).thenReturn(true);

            CallcenterException ex = assertThrows(CallcenterException.class,
                    () -> controller.forgetPassword(USER_ID, "NewPass123!", "bad-token"));
            assertTrue(ex.getMessage().contains("请在请求重置设备中重置密码"), "实际消息: " + ex.getMessage());

            verify(redisService, never()).delete("email:" + USER_ID);
            verify(userClient, never()).updatePasswordById(anyLong(), anyString());
        }
    }

    @Test
    void mismatchOverFiveTimesBurnsLinkBeforeRateLimiting() {
        springStub();
        try (MockedStatic<ParamCache> params = paramStub(true)) {
            when(redisService.valueOps(String.class)).thenReturn(typedOps);
            when(typedOps.get("email:" + USER_ID)).thenReturn("real-token");
            when(redisService.valueOps()).thenReturn(valueOps);
            when(valueOps.increment("email:try:" + USER_ID, 1L)).thenReturn(6L);
            when(redisService.expire("email:try:" + USER_ID, 5L, TimeUnit.MINUTES)).thenReturn(true);

            CallcenterException ex = assertThrows(CallcenterException.class,
                    () -> controller.forgetPassword(USER_ID, "NewPass123!", "bad-token"));
            assertTrue(ex.getMessage().contains("流量限制"), "实际消息: " + ex.getMessage());

            // 第 6 次失败：先作废本次链接，再限流
            verify(redisService).delete("email:" + USER_ID);
            verify(userClient, never()).updatePasswordById(anyLong(), anyString());
        }
    }
}
