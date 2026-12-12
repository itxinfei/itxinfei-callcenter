package com.itxinfei.callcenter.system.api.cache;

import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.system.api.cache.dict.DictCache;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import com.itxinfei.callcenter.system.api.support.SpringUtilStub;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.concurrent.Callable;

import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.I18N_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

/**
 * 字典缓存：
 * <ul>
 *   <li>缓存 key = 语种:字典类型，缺省语种 zh-CN</li>
 *   <li>按 code 取值时多个匹配用 | 连接（StringPool.SPILT）</li>
 * </ul>
 */
class DictCacheTest {

    @BeforeAll
    static void setUp() {
        SpringUtilStub.install();
    }

    private static SelectDTO item(String code, String name) {
        SelectDTO dto = new SelectDTO();
        dto.setCode(code);
        dto.setName(name);
        return dto;
    }

    @SuppressWarnings("unchecked")
    private static String captureKey(String localeHeader, List<SelectDTO> returned) throws Exception {
        try (MockedStatic<WebUtil> web = mockStatic(WebUtil.class);
             MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            web.when(() -> WebUtil.getHeader(I18N_KEY)).thenReturn(localeHeader);
            cache.when(() -> CacheUtil.get(anyString(), anyString(), any(), any(Callable.class)))
                    .thenReturn(returned);

            DictCache.getDictByType("call.result");

            ArgumentCaptor<Object> keyCaptor = ArgumentCaptor.forClass(Object.class);
            cache.verify(() -> CacheUtil.get(eq(CacheNames.DICT_KEY), eq(CacheNames.DICT_TYPE_KEY),
                    keyCaptor.capture(), any(Callable.class)));
            return String.valueOf(keyCaptor.getValue());
        }
    }

    @Test
    void getDictByType_usesHeaderLocaleInCacheKey() throws Exception {
        assertEquals("en-US:call.result", captureKey("en-US", List.of()));
    }

    @Test
    void getDictByType_defaultsToChinaLocaleWhenHeaderMissing() throws Exception {
        assertEquals("zh-CN:call.result", captureKey(null, List.of()));
    }

    @Test
    void getDictByTypeAndCodeJoinsMatchesWithPipe() {
        try (MockedStatic<WebUtil> web = mockStatic(WebUtil.class);
             MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            web.when(() -> WebUtil.getHeader(I18N_KEY)).thenReturn("zh-CN");
            cache.when(() -> CacheUtil.get(anyString(), anyString(), any(), any(Callable.class)))
                    .thenReturn(List.of(item("a", "甲"), item("b", "乙"), item("a", "丙")));

            assertEquals("甲|丙", DictCache.getDictByTypeAndCode("call.result", "a"));
        }
    }
}
