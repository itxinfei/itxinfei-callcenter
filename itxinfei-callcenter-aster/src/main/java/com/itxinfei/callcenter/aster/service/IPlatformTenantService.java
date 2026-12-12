package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformAuditQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformAuditVO;
import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformTenantQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.platform.PlatformTenantVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.Date;

/**
 * 平台租户：列表、启停、配额、进入租户作用域令牌、审计。
 */
public interface IPlatformTenantService {

    Pg<PlatformTenantVO> page(PlatformTenantQueryVO query);

    PlatformTenantVO detail(String tenantCode);

    PlatformTenantVO current();

    boolean changeStatus(String tenantCode, boolean enabled, String reason);

    boolean updateQuota(String tenantCode, Integer accountNumber, Date expireTime, String reason);

    EnterResult enter(String tenantCode, String reason, Integer minutes);

    Pg<PlatformAuditVO> auditPage(PlatformAuditQueryVO query);

    record EnterResult(String accessToken, String tokenType, long expiresIn, String tenantCode,
                       String operator, String reason, Date expireTime) {
    }
}
