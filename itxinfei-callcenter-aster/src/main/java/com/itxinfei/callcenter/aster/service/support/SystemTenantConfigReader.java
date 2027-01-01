package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.system.api.cache.SystemCache;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 租户设置读取的默认实现：走 system 服务 Feign（结果带 Redis 缓存）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class SystemTenantConfigReader implements TenantConfigReader {

    @Override
    public Map<String, String> read(String tenantCode) {
        return SystemCache.getTenantConfig(tenantCode);
    }
}
