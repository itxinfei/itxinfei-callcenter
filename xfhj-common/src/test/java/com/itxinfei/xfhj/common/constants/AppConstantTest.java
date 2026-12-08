package com.itxinfei.xfhj.common.constants;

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
        assertEquals("/core/user/list", AppConstant.stripServicePrefix("/xfhj-system/core/user/list"));
        assertEquals("/seat/page", AppConstant.stripServicePrefix("/xfhj-aster/seat/page"));
        assertEquals("/auth/login", AppConstant.stripServicePrefix("/xfhj-auth/auth/login"));
        assertEquals("/file/upload", AppConstant.stripServicePrefix("/xfhj-resource/file/upload"));
    }

    @Test
    void stripServicePrefixKeepsPathWithoutPrefix() {
        assertEquals("/core/user/list", AppConstant.stripServicePrefix("/core/user/list"));
        assertEquals("/xfhj-unknown/core", AppConstant.stripServicePrefix("/xfhj-unknown/core"));
    }

    @Test
    void stripServicePrefixDoesNotStripPartialMatch() {
        // 前缀必须整体命中「/xfhj-xxx」这一段，不能被更长前缀串 substr 误切
        assertEquals("/xfhj-systemx/core", AppConstant.stripServicePrefix("/xfhj-systemx/core"));
        assertEquals("/xfhj", AppConstant.stripServicePrefix("/xfhj"));
        // 恰好等于服务前缀本身（无尾随斜杠）时不剥，避免归一化成空串
        assertEquals("/xfhj-system", AppConstant.stripServicePrefix("/xfhj-system"));
    }

    @Test
    void servicePrefixMapContainsAllBusinessServices() {
        var map = AppConstant.SERVICE_PREFIX_MAP;
        assertEquals("xfhj-system", map.get("com.itxinfei.xfhj.system"));
        assertEquals("xfhj-user", map.get("com.itxinfei.xfhj.user"));
        assertEquals("xfhj-resource", map.get("com.itxinfei.xfhj.resource"));
        assertEquals("xfhj-auth", map.get("com.itxinfei.xfhj.auth"));
        assertEquals("xfhj-aster", map.get("com.itxinfei.xfhj.aster"));
        assertEquals("xfhj-maxkb", map.get("com.itxinfei.xfhj.maxkb"));
        assertTrue(map.size() >= 6, "服务前缀映射不应缺项");
    }
}
