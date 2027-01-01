package com.itxinfei.callcenter.system.api.feign;

import com.itxinfei.callcenter.system.api.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.rsp.R;

import java.util.List;
import java.util.Map;

/**
 * 系统服务客户端
 *
 * @author itxinfei（心飞为你飞）
 */
@FeignClient(value = AppConstant.ITXINFEI_CALLCENTER_SYSTEM, fallback = SystemClientFallback.class, path = "/feign/core/")
public interface SystemClient {

    /**
     * 查询部门所有下级部门id
     *
     * @author itxinfei（心飞为你飞）
     */
    @GetMapping("/org/queryChildById")
    R<List<Long>> queryChildOrgById(@RequestParam("id") Long id);

    @GetMapping("/org/queryOrgById")
    R<OrgDTO> queryOrgById(@RequestParam("orgId") Long orgId);

    @GetMapping("/client/getClientByClientCode")
    R<ClientDTO> getClientByClientCode(@RequestParam("clientCode") String clientCode);

    @GetMapping("/function/getUrlsByRoleIds")
    R<List<String>> getUrlsByRoleIds(@RequestParam("roleIds") List<Long> roleIds, @RequestParam("clientCode") String clientCode);

    @GetMapping("/tenant/getTenantByCode")
    R<TenantDTO> getTenantByCode(@RequestParam("tenantCode") String tenantCode);

    @GetMapping("/function/getMenuListByRole")
    R<List<FunctionDTO>> getMenuListByRole(@RequestParam("roleIds") List<Long> roleIds, @RequestParam("clientCode") String clientCode, @RequestParam("topMenuId") Long topMenuId);

    /**
     * 查询角色持有的功能码（按钮级权限点，如 cdr:phone:plain）
     *
     * @author itxinfei（心飞为你飞）
     */
    @GetMapping("/function/getCodesByRoleIds")
    R<List<String>> getCodesByRoleIds(@RequestParam("roleIds") List<Long> roleIds, @RequestParam("clientCode") String clientCode);

    /**
     * 按租户编码读取租户设置（tb_core_tenant.config JSON）
     *
     * @author itxinfei（心飞为你飞）
     */
    @GetMapping("/tenant/getConfig")
    R<Map<String, String>> getTenantConfig(@RequestParam("tenantCode") String tenantCode);

    @GetMapping("/dataScope/getDataScopeByRole")
    R<List<DataScopeDTO>> getDataScopeByRole(@RequestParam("roleIds") List<Long> roleIds, @RequestParam("clientCode") String clientCode);

    @GetMapping("/role/getRoleNameByIds")
    R<List<String>> getRoleNameByIds(@RequestParam("roleIds") List<Long> roleIds);

    @GetMapping("/city/getCityByCode")
    R<CityDTO> getCityByCode(@RequestParam("code") String code);
}
