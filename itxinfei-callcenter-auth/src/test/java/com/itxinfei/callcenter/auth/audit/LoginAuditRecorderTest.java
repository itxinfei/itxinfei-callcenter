package com.itxinfei.callcenter.auth.audit;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.exception.client.LogClient;
import com.itxinfei.callcenter.platform.exception.model.LoginLogDTO;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author itxinfei（心飞为你飞）
 */
class LoginAuditRecorderTest {

    private LogClient logClient;
    private LoginAuditRecorder recorder;

    @BeforeEach
    void setUp() {
        logClient = mock(LogClient.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<LogClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(logClient);
        recorder = new LoginAuditRecorder(provider);
    }

    private TokenParameter parameter(String grantType, String loginId, String phone) {
        TokenParameter parameter = new TokenParameter();
        parameter.setGrantType(grantType);
        parameter.setLoginId(loginId);
        parameter.setPhone(phone);
        return parameter;
    }

    @Test
    void recordSuccess_fillsAccountResultAndIp() {
        CoreUserDTO user = new CoreUserDTO();
        user.setLoginId("agent001");
        user.setNickName("张三");

        try (var webUtil = mockStatic(WebUtil.class);
             var shield = mockStatic(ShieldUtil.class)) {
            HttpServletRequest request = mock(HttpServletRequest.class);
            webUtil.when(WebUtil::getRequest).thenReturn(request);
            webUtil.when(() -> WebUtil.getIp(request)).thenReturn("10.0.0.9");
            shield.when(ShieldUtil::getClientCodeFromHeader).thenReturn("web-admin");

            recorder.recordSuccess(user, parameter("password", "agent001", null));
        }

        ArgumentCaptor<LoginLogDTO> captor = ArgumentCaptor.forClass(LoginLogDTO.class);
        verify(logClient).saveLoginLog(captor.capture());
        LoginLogDTO dto = captor.getValue();
        assertEquals("agent001", dto.getUserCode());
        assertEquals("张三", dto.getUserName());
        assertEquals("password", dto.getGrantType());
        assertEquals("10.0.0.9", dto.getLoginIp());
        assertEquals("web-admin", dto.getClientCode());
        assertEquals("itxinfei-callcenter-auth", dto.getServerName());
        assertEquals(0, dto.getResult());
        assertTrue(dto.isSuccess());
        assertNotNull(dto.getLoginTime());
        assertFalse(dto.getLoginTime().isEmpty());
    }

    @Test
    void recordFail_fallsBackToPhoneWhenLoginIdMissing() {
        recorder.recordFail(parameter("phone", null, "13800000000"), "验证码错误");

        ArgumentCaptor<LoginLogDTO> captor = ArgumentCaptor.forClass(LoginLogDTO.class);
        verify(logClient).saveLoginLog(captor.capture());
        LoginLogDTO dto = captor.getValue();
        assertEquals("13800000000", dto.getUserCode());
        assertEquals(1, dto.getResult());
        assertEquals("验证码错误", dto.getFailReason());
        assertFalse(dto.isSuccess());
    }

    @Test
    void recordFail_truncatesLongReason() {
        String longReason = "x".repeat(500);
        recorder.recordFail(parameter("password", "agent001", null), longReason);

        ArgumentCaptor<LoginLogDTO> captor = ArgumentCaptor.forClass(LoginLogDTO.class);
        verify(logClient).saveLoginLog(captor.capture());
        assertEquals(200, captor.getValue().getFailReason().length());
    }

    @Test
    void recordFail_withoutRequestContextStillWritesAuditWithoutIp() {
        try (var webUtil = mockStatic(WebUtil.class)) {
            webUtil.when(WebUtil::getRequest).thenReturn(null);
            recorder.recordFail(parameter("password", "agent001", null), "密码错误");
        }

        ArgumentCaptor<LoginLogDTO> captor = ArgumentCaptor.forClass(LoginLogDTO.class);
        verify(logClient).saveLoginLog(captor.capture());
        assertEquals("", captor.getValue().getLoginIp());
        assertEquals("密码错误", captor.getValue().getFailReason());
    }

    @Test
    void record_doesNotFailWhenLogClientAbsent() {
        @SuppressWarnings("unchecked")
        ObjectProvider<LogClient> emptyProvider = mock(ObjectProvider.class);
        when(emptyProvider.getIfAvailable()).thenReturn(null);
        LoginAuditRecorder noClientRecorder = new LoginAuditRecorder(emptyProvider);

        CoreUserDTO user = new CoreUserDTO();
        user.setLoginId("agent001");

        // 没有日志客户端时只写审计文件，不能抛异常拖垮登录
        noClientRecorder.recordSuccess(user, parameter("password", "agent001", null));

        verify(logClient, never()).saveLoginLog(any());
    }
}
