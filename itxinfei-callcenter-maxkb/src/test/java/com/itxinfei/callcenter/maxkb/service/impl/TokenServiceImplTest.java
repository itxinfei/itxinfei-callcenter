package com.itxinfei.callcenter.maxkb.service.impl;

import com.itxinfei.callcenter.maxkb.client.TokenClient;
import com.itxinfei.callcenter.maxkb.client.po.TokenPO;
import com.itxinfei.callcenter.maxkb.config.property.MaxKBProperty;
import com.itxinfei.callcenter.platform.exception.CallcenterFeignException;
import com.itxinfei.callcenter.platform.rsp.R;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import retrofit2.Response;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TokenServiceImpl} 的令牌桶口径：
 * <ul>
 *   <li>桶里没有令牌才回源刷新；刷新成功写入 3 小时过期</li>
 *   <li>刷新失败抛 Rpc，不能静默返回空令牌</li>
 *   <li>桶里有令牌时不再回源</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TokenServiceImplTest {

    private static final String TOKEN_KEY = "maxkb:token";

    @Mock
    private RedissonClient redissonClient;
    @Mock
    private TokenClient tokenClient;
    @Mock
    private MaxKBProperty maxKBProperty;
    @Mock
    private RBucket<String> bucket;

    private TokenServiceImpl service;

    @BeforeEach
    void setUp() {
        // getBucket 是泛型方法，when(...).thenReturn 类型对不上，用 doReturn 绕开
        org.mockito.Mockito.doReturn(bucket).when(redissonClient).getBucket(TOKEN_KEY);
        when(maxKBProperty.getUsername()).thenReturn("admin");
        when(maxKBProperty.getPassword()).thenReturn("123456");
        service = new TokenServiceImpl(redissonClient, tokenClient, maxKBProperty);
    }

    private Response<R<TokenPO>> refreshOk(String token) {
        // TokenPO 只有 @Builder 生成的全参构造，用 builder
        return Response.success(R.data(TokenPO.builder().token(token).build()));
    }

    @Test
    void missingTokenRefreshesAndStoresWithTtl() {
        when(bucket.isExists()).thenReturn(false);
        when(bucket.get()).thenReturn("tk-1");
        when(tokenClient.refresh(any())).thenReturn(refreshOk("tk-1"));

        String token = service.getToken();

        assertEquals("tk-1", token);
        verify(bucket).set("tk-1", Duration.ofHours(3));
    }

    @Test
    void failedRefreshThrowsRpcInsteadOfReturningNull() {
        when(bucket.isExists()).thenReturn(false);
        when(tokenClient.refresh(any()))
                .thenReturn(Response.error(401, ResponseBody.create(MediaType.parse("application/json"), "{}")));

        // CallcenterError.Rpc 实际抛 CallcenterFeignException（extends RuntimeException，不是 CallcenterException 子类）
        CallcenterFeignException ex = assertThrows(CallcenterFeignException.class, () -> service.getToken());
        org.junit.jupiter.api.Assertions.assertTrue(ex.getMessage().contains("rpc异常"),
                "实际消息: " + ex.getMessage());

        verify(bucket, never()).set(anyString(), any(Duration.class));
    }

    @Test
    void existingTokenSkipsRefresh() {
        when(bucket.isExists()).thenReturn(true);
        when(bucket.get()).thenReturn("cached");

        assertEquals("cached", service.getToken());

        verify(tokenClient, never()).refresh(any());
    }
}
