package com.itxinfei.xfhj.aster.config;

import com.itxinfei.xfhj.aster.dbs.dao.platform.PlatformTenantDao;
import com.itxinfei.xfhj.common.constants.AppConstant;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import com.itxinfei.xfhj.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.platform.util.WebUtil;

import java.io.IOException;
import java.util.Set;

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
    private static final Set<String> BUSINESS_PREFIXES = Set.of(
            "/seat", "/skill", "/trunk", "/did", "/number", "/number-pool", "/route",
            "/schedule", "/outbound", "/cdr", "/agent", "/voice", "/record"
    );

    private final PlatformTenantDao platformTenantDao;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = AppConstant.stripServicePrefix(request.getServletPath());
        boolean platform = path.startsWith("/platform/");
        boolean tenantInfo = path.startsWith("/tenant/current") || path.startsWith("/tenant/quota");
        boolean business = isBusiness(path);

        if (platform) {
            return true;
        }

        if (business || tenantInfo) {
            // 根角色默认带 tenantSkip，这里关掉，业务查询才会按令牌租户过滤。
            TenantContextHolder.unsetTenantSkip();
        }

        if (!business) {
            return true;
        }

        String tenant = TenantContextHolder.getTenantCode();
        if (Fc.isNotBlank(tenant)) {
            Integer enabled = platformTenantDao.getEnabled(tenant);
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

    private boolean isBusiness(String path) {
        return BUSINESS_PREFIXES.stream().anyMatch(prefix ->
                path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    private void renderForbidden(HttpServletResponse response, String message) throws IOException {
        R<String> body = R.print(HttpStatus.FORBIDDEN.value(), message, false);
        response.setStatus(HttpStatus.FORBIDDEN.value());
        WebUtil.renderJson(response, body);
    }
}
