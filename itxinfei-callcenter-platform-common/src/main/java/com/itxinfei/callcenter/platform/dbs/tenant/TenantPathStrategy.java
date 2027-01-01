package com.itxinfei.callcenter.platform.dbs.tenant;

/**
 * 路径级租户策略（DEC-04 统一表的策略取值）。
 *
 * @author itxinfei（心飞为你飞）
 */
public enum TenantPathStrategy {

    /**
     * 全局：跳过租户过滤，保留跨租户查询能力。
     * <p><b>前提</b>：该路径下的每个端点必须在 Controller/Service 自带 isRoot 或等价鉴权——
     * 前缀放行等于默认信任，漏一个就是水平越权面（{@code /core/tenant/list} 曾漏，2026-12-20 补齐）。</p>
     */
    GLOBAL,

    /**
     * 强制租户过滤：关闭 tenantSkip（含根/平台令牌），只按令牌租户出数，并校验租户存在与启用状态。
     */
    STRICT
}
