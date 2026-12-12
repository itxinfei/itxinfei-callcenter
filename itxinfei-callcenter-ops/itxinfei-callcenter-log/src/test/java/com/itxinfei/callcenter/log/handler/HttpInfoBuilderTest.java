package com.itxinfei.callcenter.log.handler;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * HttpInfoBuilder：按 url 缓存 HttpInfoHandler，未注册 url 直接报错。
 */
class HttpInfoBuilderTest {

    private String uniqueUrl() {
        return "/monitor/" + UUID.randomUUID();
    }

    @Test
    void getHandler_unknownUrlThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> HttpInfoBuilder.getHandler(uniqueUrl()));
    }

    @Test
    void newHandler_cachesBySameUrl() {
        String url = uniqueUrl();

        HttpInfoHandler first = HttpInfoBuilder.newHandler(url, List.of(), null, null);
        HttpInfoHandler second = HttpInfoBuilder.newHandler(url, List.of(), null, null);

        assertNotNull(first);
        assertSame(first, second, "同一 url 应复用缓存实例");
    }

    @Test
    void newHandler_differentUrlBuildsNewInstance() {
        HttpInfoHandler first = HttpInfoBuilder.newHandler(uniqueUrl(), List.of(), null, null);
        HttpInfoHandler second = HttpInfoBuilder.newHandler(uniqueUrl(), List.of(), null, null);

        assertNotSame(first, second, "不同 url 应各自建实例");
    }
}
