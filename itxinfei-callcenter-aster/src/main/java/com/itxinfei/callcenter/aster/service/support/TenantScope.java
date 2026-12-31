package com.itxinfei.callcenter.aster.service.support;

import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 业务接口的租户作用域。
 *
 * <p>租户只允许来自登录令牌（TenantContextHolder），请求体或查询参数里的 tenantCode 只能与当前租户一致，
 * 不能借此切到其他租户。平台管理员需要跨租户时，先通过平台接口签发短期租户作用域令牌。</p>
 */
public final class TenantScope {

    public static final String DEFAULT_TENANT = "000000";

    private TenantScope() {
    }

    public static String current() {
        String tenant = TenantContextHolder.getTenantCode();
        CallcenterAssert.notEmpty(tenant, CallcenterError.Auth, "当前登录用户缺少租户上下文");
        return tenant.trim();
    }

    /**
     * 校验请求里的租户与当前令牌租户一致；不传则直接使用当前租户。
     */
    public static String current(String requestedTenant) {
        String current = current();
        if (Fc.isNotBlank(requestedTenant) && !Objects.equals(requestedTenant.trim(), current)) {
            CallcenterAssert.isTrue(false, CallcenterError.Auth,
                    "业务接口不能指定其他租户，请先申请租户作用域令牌");
        }
        return current;
    }

    /**
     * 当前租户下是否包含这条记录。
     *
     * <p>没有租户上下文时不做租户过滤：定时任务（通道看门狗）、AMI/AGI 回调这些服务端内部线程本来就没有登录态，
     * 走严格校验会让它们每次扫描都抛「缺少租户上下文」，悬挂通道永远回收不了。HTTP 接口一定有令牌租户，
     * 所以放开内部线程不会造成越权。</p>
     */
    public static boolean isCurrentTenant(String tenantCode) {
        if (Fc.isBlank(tenantCode)) {
            return false;
        }
        String current = TenantContextHolder.getTenantCode();
        return Fc.isBlank(current) || Objects.equals(tenantCode.trim(), current.trim());
    }

    /**
     * 仅平台接口使用：显式绕过租户条件，调用方仍需自行校验平台权限并写审计。
     */
    public static <T> T platformQuery(Supplier<T> supplier) {
        return TenantManager.withoutTenantCondition(supplier);
    }
}
