package com.itxinfei.callcenter.system.api.cache;

import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.system.api.cache.param.ParamCache;
import com.itxinfei.callcenter.system.api.support.SpringUtilStub;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

/**
 * 系统参数缓存的类型转换与默认值口径：
 * <ul>
 *   <li>命中缓存直接返回字符串</li>
 *   <li>空值回落 defaultValue</li>
 *   <li>数字/布尔解析缺失时为 null 或走默认值</li>
 * </ul>
 */
class ParamCacheTest {

    @BeforeAll
    static void setUp() {
        SpringUtilStub.install();
    }

    @SuppressWarnings("unchecked")
    private static MockedStatic<CacheUtil> cacheReturning(Object value) {
        MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class);
        cache.when(() -> CacheUtil.get(anyString(), anyString(), any(), any(Callable.class)))
                .thenReturn(value);
        return cache;
    }

    @Test
    void getString_returnsCachedValue() {
        try (MockedStatic<CacheUtil> cache = cacheReturning("心飞呼叫")) {
            assertEquals("心飞呼叫", ParamCache.getString("sys.title"));
        }
    }

    @Test
    void getStringBlankFallsBackToDefault() {
        try (MockedStatic<CacheUtil> cache = cacheReturning("  ")) {
            assertEquals("默认标题", ParamCache.getString("sys.title", "默认标题"));
        }
    }

    @Test
    void getIntParsesNumericValue() {
        try (MockedStatic<CacheUtil> cache = cacheReturning("12")) {
            assertEquals(12, ParamCache.getInt("seat.max"));
        }
    }

    @Test
    void getIntMissingFallsBackToDefault() {
        try (MockedStatic<CacheUtil> cache = cacheReturning(null)) {
            assertEquals(7, ParamCache.getInt("seat.max", 7));
        }
    }

    @Test
    void getBooleanMissingFallsBackToDefault() {
        try (MockedStatic<CacheUtil> cache = cacheReturning(null)) {
            assertFalse(ParamCache.getBoolean("call.record.enabled", false));
        }
    }
}
