package com.itxinfei.callcenter.system.api.feign;

import com.itxinfei.callcenter.system.api.dto.*;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.rsp.R;

import java.util.List;
import java.util.Map;

/**
 * @author itxinfei（心飞为你飞）
 */
@Component
public class SystemClientFallback implements SystemClient {

    @Override
    public R<List<Long>> queryChildOrgById(Long id) {
        return R.fail("查询失败");
    }

    @Override
    public R<OrgDTO> queryOrgById(Long orgId) {
        return R.fail("查询失败");
    }

    @Override
    public R<ClientDTO> getClientByClientCode(String clientCode) {
        return R.fail("查询失败");
    }

    @Override
    public R<List<String>> getUrlsByRoleIds(List<Long> roleIds, String clientCode) {
        return R.fail("查询失败");
    }

    @Override
    public R<TenantDTO> getTenantByCode(String tenantCode) {
        return R.fail("查询失败");
    }

    @Override
    public R<List<FunctionDTO>> getMenuListByRole(List<Long> roleIds, String clientCode, Long topMenuId) {
        return R.fail("查询失败");
    }

    @Override
    public R<List<String>> getCodesByRoleIds(List<Long> roleIds, String clientCode) {
        // 降级返回空列表：拿不到功能码时按"无明文/导出权限"处理，宁可拒不可放
        return R.data(java.util.List.of());
    }

    @Override
    public R<Map<String, String>> getTenantConfig(String tenantCode) {
        // 降级返回空设置：录音告知音开关缺省视为开、无音频文件则不播，不影响外呼主流程
        return R.data(java.util.Map.of());
    }

    @Override
    public R<List<DataScopeDTO>> getDataScopeByRole(List<Long> roleIds, String clientCode) {
        return R.fail("查询失败");
    }

    @Override
    public R<List<String>> getRoleNameByIds(List<Long> roleIds) {
        return R.fail("查询失败");
    }

    @Override
    public R<CityDTO> getCityByCode(String code) {
        return R.fail("查询失败");
    }
}
