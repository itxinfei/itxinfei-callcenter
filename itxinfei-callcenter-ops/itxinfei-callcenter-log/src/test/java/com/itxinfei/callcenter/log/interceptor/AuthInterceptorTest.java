package com.itxinfei.callcenter.log.interceptor;

import com.itxinfei.callcenter.log.properties.AuthInfoConfiguration;
import com.itxinfei.callcenter.platform.exception.throwable.BusinessException;
import okhttp3.FormBody;
import okhttp3.Interceptor;
import okhttp3.Request;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 接口监控鉴权拦截器：token 位置改写（HEADER/FORM/QUERY）、前后缀拼接、异常包装。
 */
@ExtendWith(MockitoExtension.class)
class AuthInterceptorTest {

    @Mock
    private Interceptor.Chain chain;

    private Request buildRequest(String url) {
        return new Request.Builder().url(url).get().build();
    }

    private Request buildFormRequest(String url, FormBody form) {
        return new Request.Builder().url(url).post(form).build();
    }

    private AuthInfoConfiguration config(AuthInfoConfiguration.AuthTokenPosition position) {
        AuthInfoConfiguration cfg = new AuthInfoConfiguration();
        cfg.setToken("tk");
        cfg.setTokenName("Authorization");
        cfg.setTokenPosition(position);
        return cfg;
    }

    private Request runAndGetPassedRequest(Request original, AuthInfoConfiguration cfg) throws Exception {
        when(chain.request()).thenReturn(original);
        new AuthInterceptor(cfg).intercept(chain);
        ArgumentCaptor<Request> captor = ArgumentCaptor.forClass(Request.class);
        verify(chain).proceed(captor.capture());
        return captor.getValue();
    }

    @Test
    void nullAuthInfoPassesOriginalRequestThrough() throws Exception {
        Request original = buildRequest("http://localhost:9999/x");
        when(chain.request()).thenReturn(original);

        new AuthInterceptor(null).intercept(chain);

        ArgumentCaptor<Request> captor = ArgumentCaptor.forClass(Request.class);
        verify(chain).proceed(captor.capture());
        assertSame(original, captor.getValue(), "未配置鉴权时应原样放行");
    }

    @Test
    void headerPositionAddsTokenHeader() throws Exception {
        Request passed = runAndGetPassedRequest(
                buildRequest("http://localhost:9999/x"),
                config(AuthInfoConfiguration.AuthTokenPosition.HEADER));

        assertEquals("tk", passed.header("Authorization"));
    }

    @Test
    void queryPositionAppendsTokenQuery() throws Exception {
        Request passed = runAndGetPassedRequest(
                buildRequest("http://localhost:9999/x"),
                config(AuthInfoConfiguration.AuthTokenPosition.QUERY));

        assertEquals("tk", passed.url().queryParameter("Authorization"));
    }

    @Test
    void formPositionAppendsTokenField() throws Exception {
        FormBody form = new FormBody.Builder().add("account", "admin").build();
        Request passed = runAndGetPassedRequest(
                buildFormRequest("http://localhost:9999/x", form),
                config(AuthInfoConfiguration.AuthTokenPosition.FORM));

        assertTrue(passed.body() instanceof FormBody, "改写后仍是表单体");
        FormBody body = (FormBody) passed.body();
        assertEquals(2, body.size());
        assertEquals("Authorization", body.encodedName(1));
        assertEquals("tk", body.encodedValue(1));
        assertEquals("admin", body.encodedValue(0), "原有表单参数应保留");
    }

    @Test
    void prefixAndSuffixAreSplicedAroundToken() throws Exception {
        AuthInfoConfiguration cfg = config(AuthInfoConfiguration.AuthTokenPosition.HEADER);
        cfg.setTokenPrefix("Bearer");
        cfg.setTokenSuffix("raw");

        Request passed = runAndGetPassedRequest(
                buildRequest("http://localhost:9999/x"), cfg);

        assertEquals("Bearer tk raw", passed.header("Authorization"));
    }

    @Test
    void unsupportedTokenPositionIsWrappedAsBusinessException() {
        AuthInfoConfiguration cfg = config(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> runAndGetPassedRequest(buildRequest("http://localhost:9999/x"), cfg));

        assertTrue(ex.getMessage().contains("请求token出错"),
                "实际消息：" + ex.getMessage());
    }
}
