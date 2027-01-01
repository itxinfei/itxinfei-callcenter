package com.itxinfei.callcenter.system.api.tenant;

import java.util.Collection;

/**
 * 租户删除前的业务数据守卫。
 *
 * <p>底座只负责账号、组织、角色等平台数据，呼叫中心业务表由业务模块持有。
 * 删除租户前必须由业务模块确认没有残留资源，避免平台接口被绕过页面守卫后误删。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface TenantDeleteGuard {

    /**
     * 校验租户是否已经没有业务数据。
     *
     * @param tenantCodes 待删除租户编码
     */
    void assertDeletable(Collection<String> tenantCodes);
}
