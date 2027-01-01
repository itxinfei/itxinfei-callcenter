package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.system.api.cache.SystemCache;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 功能码查询默认实现：system 服务 Feign（结果带 Redis 缓存）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
public class SystemFunctionCodeProvider implements FunctionCodeProvider {

    @Override
    public List<String> listByRole(List<Long> roleIds, String clientCode) {
        return SystemCache.getCodesByRoleIds(roleIds, clientCode);
    }
}
