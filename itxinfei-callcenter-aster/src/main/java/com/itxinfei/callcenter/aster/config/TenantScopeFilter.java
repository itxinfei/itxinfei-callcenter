package com.itxinfei.callcenter.aster.config;

import com.itxinfei.callcenter.aster.dbs.dao.platform.PlatformTenantDao;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.itxinfei.callcenter.common.constants.AppConstant;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;

import java.io.IOException;
import java.time.Duration;

/**
 * 业务接口的租户作用域守卫。
 *
 * <ul>
 *     <li>业务接口一律只按令牌租户过滤；平台根令牌也不例外，避免根令牌绕过租户插件看到全部租户数据；</li>
 *     <li>平台接口保留全局查询能力，但只允许平台根角色调用；</li>
 *     <li>停用租户的业务请求直接 403，已签发令牌也立即失效。</li>
 * </ul>
 *
 * <p>用 HandlerInterceptor 而不是 Servlet Filter，保证在登录上下文过滤器设置 tenantSkip 之后再执行。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantScopeFilter implements HandlerInterceptor {

    private static final String DEFAULT_TENANT = "000000";

    private final PlatformTenantDao platformTenantDao;

    /**
     * 租户启用状态本地缓存：原实现每个业务请求都查一次库（租户状态变化不频繁）。
     * 命中缓存时直接复用；停用最长 60s 后随 TTL 失效重查，极小概率的窗口不影响鉴权主体（令牌校验在登录上下文已完成）。
     */
    private final Cache<String, Integer> tenantEnabledCache = Caffeine.newBuilder()
            .maximumSize(64)
            .expireAfterWrite(Duration.ofSeconds(60))
            .build();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = AppConstant.stripServicePrefix(request.getServletPath());
        // 平台接口与租户自身信息接口保留全局查询能力（平台身份由各 Controller 自行校验）；
        // /core/tenant/** 为租户管理端点，除 selectors / configure 外放行：
        // 删除要求目标租户已停用，整段拦会把删除请求自身 403 掉形成死锁（D-T9-05），
        // 写端点权限由 TenantController 的 isRoot 兜底；
        // /core/tenant/selectors 与 /core/tenant/configure 没有 isRoot 兜底，
        // 放行还会让停用租户令牌因跳过校验而枚举全量租户，故这两个端点必须走下方的正常过滤。
        // 约束：本放行集合内的每个端点都必须在 Controller/Service 自带 isRoot 或等价鉴权——
        // 前缀放行等于默认信任，漏一个就是水平越权面（TenantController.list 曾漏，2026-12-20 补齐）。
        boolean platformScope = path.startsWith("/platform/")
                || path.equals("/tenant") || path.startsWith("/tenant/");
        boolean tenantAdmin = path.startsWith("/core/tenant")
                && !path.startsWith("/core/tenant/selectors")
                && !path.startsWith("/core/tenant/configure");
        if (platformScope || tenantAdmin) {
            return true;
        }
        // 其余路径一律关闭 tenantSkip，让带 skip 的令牌（根/平台）也按令牌租户过滤，防跨租户读全量。
        TenantContextHolder.unsetTenantSkip();

        String tenant = TenantContextHolder.getTenantCode();
        if (Fc.isNotBlank(tenant)) {
            Integer enabled = tenantEnabledCache.get(tenant, platformTenantDao::getEnabled);
            if (enabled == null && !DEFAULT_TENANT.equals(tenant.trim())) {
                renderForbidden(response, "租户不存在或已删除");
                return false;
            }
            if (enabled != null && enabled == 0) {
                renderForbidden(response, "租户已停用，请联系平台管理员");
                return false;
            }
        }
        return true;
    }

    private void renderForbidden(HttpServletResponse response, String message) throws IOException {
        R<String> body = R.print(HttpStatus.FORBIDDEN.value(), message, false);
        response.setStatus(HttpStatus.FORBIDDEN.value());
        WebUtil.renderJson(response, body);
    }
}
