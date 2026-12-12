package com.itxinfei.callcenter.common.constants;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AppConstant} 纯函数与常量表：重点覆盖 BOOT 模式下鉴权路径归一化
 * （{@code stripServicePrefix}），它是 AuthFilter 权限匹配与跳过规则的共同入口。
 */
class AppConstantTest {

    @Test
    void stripServicePrefixReturnsNullAndEmptyAsIs() {
        assertNull(AppConstant.stripServicePrefix(null));
        assertEquals("", AppConstant.stripServicePrefix(""));
    }

    @Test
    void stripServicePrefixRemovesKnownServicePrefix() {
        assertEquals("/core/user/list", AppConstant.stripServicePrefix("/itxinfei-callcenter-system/core/user/list"));
        assertEquals("/seat/page", AppConstant.stripServicePrefix("/itxinfei-callcenter-aster/seat/page"));
        assertEquals("/auth/login", AppConstant.stripServicePrefix("/itxinfei-callcenter-auth/auth/login"));
        assertEquals("/file/upload", AppConstant.stripServicePrefix("/itxinfei-callcenter-resource/file/upload"));
    }

    @Test
    void stripServicePrefixKeepsPathWithoutPrefix() {
        assertEquals("/core/user/list", AppConstant.stripServicePrefix("/core/user/list"));
        assertEquals("/itxinfei-callcenter-unknown/core", AppConstant.stripServicePrefix("/itxinfei-callcenter-unknown/core"));
    }

    @Test
    void stripServicePrefixDoesNotStripPartialMatch() {
        // 前缀必须整体命中「/itxinfei-callcenter-xxx」这一段，不能被更长前缀串 substr 误切
        assertEquals("/itxinfei-callcenter-systemx/core", AppConstant.stripServicePrefix("/itxinfei-callcenter-systemx/core"));
        assertEquals("/itxinfei-callcenter", AppConstant.stripServicePrefix("/itxinfei-callcenter"));
        // 恰好等于服务前缀本身（无尾随斜杠）时不剥，避免归一化成空串
        assertEquals("/itxinfei-callcenter-system", AppConstant.stripServicePrefix("/itxinfei-callcenter-system"));
    }

    @Test
    void servicePrefixMapContainsAllBusinessServices() {
        var map = AppConstant.SERVICE_PREFIX_MAP;
        assertEquals("itxinfei-callcenter-system", map.get("com.itxinfei.callcenter.system"));
        assertEquals("itxinfei-callcenter-user", map.get("com.itxinfei.callcenter.user"));
        assertEquals("itxinfei-callcenter-resource", map.get("com.itxinfei.callcenter.resource"));
        assertEquals("itxinfei-callcenter-auth", map.get("com.itxinfei.callcenter.auth"));
        assertEquals("itxinfei-callcenter-aster", map.get("com.itxinfei.callcenter.aster"));
        assertEquals("itxinfei-callcenter-maxkb", map.get("com.itxinfei.callcenter.maxkb"));
        assertTrue(map.size() >= 6, "服务前缀映射不应缺项");
    }
}
