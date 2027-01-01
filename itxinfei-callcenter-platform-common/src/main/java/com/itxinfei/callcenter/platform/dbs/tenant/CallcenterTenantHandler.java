package com.itxinfei.callcenter.platform.dbs.tenant;

import com.mybatisflex.core.tenant.TenantFactory;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 多租户处理
 *
 * <p>SQL 层的租户过滤开关来自上下文（tenantSkip / tenantCode / 已认证标记）与 excludeTables；
 * 路径级策略由 {@link TenantPathPolicy} 统一维护（DEC-04），本层只消费上下文结果，不重复判断路径。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Slf4j
@AllArgsConstructor
public class CallcenterTenantHandler implements TenantFactory {

    /**
     * 请求已到达但解析不出租户时使用的占位值，数据库中不存在该租户编码，查询结果为空，避免跨租户泄露
     */
    private static final String NO_TENANT_CODE = "__itxinfei-callcenter_no_tenant__";

    private final CallcenterTenantProperties properties;

    @Override
    @Deprecated
    public Object[] getTenantIds() {
        return getTenantIds(null);
    }

    @Override
    public Object[] getTenantIds(String tableName) {
        if (properties.getExcludeTables().contains(tableName) || TenantContextHolder.getTenantSkip()){
            log.debug("忽略租户过滤");
            return null;
        }
        String tenantCode = TenantContextHolder.getTenantCode();
        log.debug("当前租户为 >> {}", tenantCode);
        if (Fc.isBlank(tenantCode)) {
            //非请求线程（定时任务、MQ消费、启动任务）没有租户上下文，保持原有「不过滤」语义
            if (!TenantContextHolder.isAuthenticatedRequest()) {
                return null;
            }
            //已登录请求解析不出租户：按无租户数据处理，禁止退化为全租户可见
            log.warn("请求上下文中租户为空且未跳过，按无租户处理");
            return new Object[]{NO_TENANT_CODE};
        }
        return new Object[]{tenantCode};
    }

}
