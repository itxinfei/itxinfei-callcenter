package com.itxinfei.callcenter.platform.dbs.tenant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-04 统一表回归：路径 → 租户策略。
 *
 * <p>重点固化两件事：① 放行集合与 {@code TenantScopeFilter} 原内联判断逐条等价；
 * ② 无边界前缀的有意收紧——{@code /core/tenantx}、{@code /core/tenant/selectorsx}
 * 这类「看似命中前缀」的路径必须落回 STRICT，不得误放行。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class TenantPathPolicyTest {

    @ParameterizedTest
    @CsvSource({
            "/platform/tenant/page, GLOBAL",
            "/platform/tenant/000001/enter, GLOBAL",
            "/tenant, GLOBAL",
            "/tenant/current, GLOBAL",
            "/core/tenant/page, GLOBAL",
            "/core/tenant/000001/status, GLOBAL",
            "/core/tenant/audit/page, GLOBAL"
    })
    @DisplayName("放行集合：平台后台 / 租户自身信息 / 租户管理端点")
    void globalPaths(String path, TenantPathStrategy expected) {
        assertEquals(expected, TenantPathPolicy.resolve(path));
        assertTrue(TenantPathPolicy.isGlobal(path));
    }

    @ParameterizedTest
    @CsvSource({
            // 例外端点：无 isRoot 兜底，必须走正常过滤（顺序在 /core/tenant/** 之前）
            "/core/tenant/selectors, STRICT",
            "/core/tenant/selectors/list, STRICT",
            "/core/tenant/configure, STRICT",
            "/core/tenant/configure/detail, STRICT",
            // 业务接口：默认强制租户过滤
            "/seat/page, STRICT",
            "/cdr/stats, STRICT",
            "/trunk, STRICT",
            // 有意的边界收紧：/platformx、/tenantx、/core/tenantx 不再被无边界 startsWith 误放行
            "/core/tenantx, STRICT",
            "/platformx, STRICT",
            "/tenantx, STRICT"
    })
    @DisplayName("强制过滤集合 + 前缀边界收紧")
    void strictPaths(String path, TenantPathStrategy expected) {
        assertEquals(expected, TenantPathPolicy.resolve(path));
        assertFalse(TenantPathPolicy.isGlobal(path));
    }

    @Test
    @DisplayName("null 与未登记路径一律 STRICT（默认不信任）")
    void defaultsToStrict() {
        assertEquals(TenantPathStrategy.STRICT, TenantPathPolicy.resolve(null));
        assertEquals(TenantPathStrategy.STRICT, TenantPathPolicy.resolve(""));
        assertEquals(TenantPathStrategy.STRICT, TenantPathPolicy.resolve("/unknown/path"));
    }

    @Test
    @DisplayName("例外规则优先级高于 /core/tenant/**")
    void exceptionRulesWinOverBroaderRule() {
        // selectors/configure 排在宽规则之前，先命中先返回
        assertTrue(TenantPathPolicy.rules().indexOf(
                new TenantPathPolicy.Rule("/core/tenant/selectors/**", TenantPathStrategy.STRICT))
                < TenantPathPolicy.rules().indexOf(
                new TenantPathPolicy.Rule("/core/tenant/**", TenantPathStrategy.GLOBAL)));
    }
}
