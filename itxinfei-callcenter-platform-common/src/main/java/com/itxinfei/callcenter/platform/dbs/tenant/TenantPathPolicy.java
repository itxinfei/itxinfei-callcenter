package com.itxinfei.callcenter.platform.dbs.tenant;

import java.util.List;

/**
 * 「路径 → 租户策略」统一表（DEC-04）。
 *
 * <p>多租户在本项目分三层落地，此前只有第二层带路径判断，规则内联在
 * {@code TenantScopeFilter#preHandle} 的 if 里，既无法被单测直接覆盖，也无法与验收脚本、文档对齐。
 * 本表把路径级策略抽成唯一事实源，三层各自职责不变：</p>
 *
 * <table border="1">
 *   <caption>三层口径对照</caption>
 *   <tr><th>层</th><th>组件</th><th>职责</th><th>是否读本表</th></tr>
 *   <tr><td>1</td><td>{@link TenantContextHolderFilter}</td>
 *       <td>从登录上下文写入 tenantCode / tenantSkip / 已认证标记，不感知路径</td><td>否</td></tr>
 *   <tr><td>2</td><td>{@code aster/TenantScopeFilter}</td>
 *       <td>按路径决定放行全局还是强制租户过滤，并校验租户存在/启用</td><td><b>是</b></td></tr>
 *   <tr><td>3</td><td>{@link CallcenterTenantHandler}</td>
 *       <td>SQL 层按 excludeTables + tenantSkip + tenantCode 决定是否拼 tenant_code；
 *           非请求线程保持「空租户不过滤」</td><td>否（无路径概念）</td></tr>
 * </table>
 *
 * <p>规则顺序敏感：先命中先返回。{@code /core/tenant/selectors} 与 {@code /core/tenant/configure}
 * 必须排在 {@code /core/tenant/**} 之前——这两个端点没有 isRoot 兜底，若随前缀一起放行，
 * 停用租户的令牌会因跳过校验而枚举全量租户。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class TenantPathPolicy {

    /**
     * 单条规则：pattern 以 {@code /**} 结尾时匹配「自身或其子路径」（{@code /platform/**} 命中
     * {@code /platform} 与 {@code /platform/...}，但不命中 {@code /platformx}）；否则精确匹配。
     */
    public record Rule(String pattern, TenantPathStrategy strategy) {

        boolean matches(String path) {
            if (path == null) {
                return false;
            }
            if (pattern.endsWith("/**")) {
                String base = pattern.substring(0, pattern.length() - 3);
                return path.equals(base) || path.startsWith(base + "/");
            }
            return path.equals(pattern);
        }

        @Override
        public String toString() {
            return pattern + " -> " + strategy;
        }
    }

    /**
     * 统一策略表（不可变，顺序即优先级，先命中先返回）。
     * <p>相对原内联判断的有意收紧：原实现用无边界 {@code startsWith}，{@code /platformx}、{@code /tenantx}、
     * {@code /core/tenantx} 这类路径会被误放行；本表按「自身或子路径」匹配，一律落入默认
     * {@link TenantPathStrategy#STRICT}。这些路径无对应端点，收紧不改变任何真实接口行为。
     * （{@code /core/tenant/selectorsx} 这类例外规则的兄弟前缀仍随 {@code /core/tenant/**} 走 GLOBAL——
     * 它同样不是真实端点，租户管理域整体由 TenantController 的 isRoot 兜底。）</p>
     */
    private static final List<Rule> RULES = List.of(
            // 平台后台：全局查询能力，端点各自 isRoot 兜底（PlatformTenantController）
            new Rule("/platform/**", TenantPathStrategy.GLOBAL),
            // 租户自身信息：登录后查当前租户，全局可读（TenantInfoController / tenant/current）
            new Rule("/tenant/**", TenantPathStrategy.GLOBAL),
            // 例外：无 isRoot 兜底，必须走正常过滤（顺序在 /core/tenant/** 之前）
            new Rule("/core/tenant/selectors/**", TenantPathStrategy.STRICT),
            new Rule("/core/tenant/configure/**", TenantPathStrategy.STRICT),
            // 租户管理端点：放行由 TenantController 的 isRoot 兜底
            new Rule("/core/tenant/**", TenantPathStrategy.GLOBAL)
    );

    private TenantPathPolicy() {
    }

    /**
     * 解析路径策略：未命中任何规则一律 {@link TenantPathStrategy#STRICT}（默认不信任）。
     *
     * @param path 已剥掉服务前缀的 servletPath，如 {@code /core/tenant/page}
     */
    public static TenantPathStrategy resolve(String path) {
        for (Rule rule : RULES) {
            if (rule.matches(path)) {
                return rule.strategy();
            }
        }
        return TenantPathStrategy.STRICT;
    }

    /**
     * 是否放行全局（GLOBAL）。
     */
    public static boolean isGlobal(String path) {
        return resolve(path) == TenantPathStrategy.GLOBAL;
    }

    /**
     * 只读副本，供测试与文档核对表的完整内容。
     */
    public static List<Rule> rules() {
        return RULES;
    }
}
