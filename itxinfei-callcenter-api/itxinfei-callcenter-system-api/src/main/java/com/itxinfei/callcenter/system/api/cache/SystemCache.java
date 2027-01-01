package com.itxinfei.callcenter.system.api.cache;

import com.itxinfei.callcenter.system.api.dto.*;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.system.api.feign.SystemClient;

import java.util.List;

/**
 * 系统缓存
 *
 * @author itxinfei（心飞为你飞）
 **/
public class SystemCache {

    private static final SystemClient SYSTEM_CLIENT;

    static {
        SYSTEM_CLIENT = SpringUtil.getBean(SystemClient.class);
    }

    /**
     * 获取部门名称
     *
     * @author itxinfei（心飞为你飞）
     * @param orgId 组织机构ID
     * @return 组织机构名称
     **/
    public static String getOrgName(Long orgId) {
        OrgDTO org = getOrg(orgId);
        if (Fc.isNull(org)){
            return StringPool.EMPTY;
        }
        return org.getName();
    }

    /**
     * 通过ID获取部门
     * 
     * @param orgId 组织机构ID
     * @return 部门详情
     */
    public static OrgDTO getOrg(Long orgId){
        return CacheUtil.get(CacheNames.ORG_KEY,CacheNames.ORG_DETAIL_KEY,orgId,() -> {
            R<OrgDTO> r = SYSTEM_CLIENT.queryOrgById(orgId);
            return r.getData();
        });
    }

    /**
     * 根据部门ID获取下级所有ID
     * 
     * @param orgId 组织机构ID
     * @return 下级ID列表
     */
    public static List<Long> getChildIdOrgById(Long orgId) {
        return CacheUtil.get(CacheNames.ORG_KEY,CacheNames.ORG_CHILDID_KEY,orgId,() -> {
            R<List<Long>> r = SYSTEM_CLIENT.queryChildOrgById(orgId);
            return r.getData();
        });
    }
    
    /**
     * 获取地区名称
     *
     * @author itxinfei（心飞为你飞）
     * @param code 地区CODE
     * @return java.lang.String
     **/
    public static String getCityName(String code) {
        CityDTO city = getCity(code);
        if (Fc.isNull(city)){
            return StringPool.EMPTY;
        }
        return city.getFullname();
    }

    /**
     * 通过CODE获取地区
     *
     * @author itxinfei（心飞为你飞）
     * @param code 城市CODE
     * @return 城市详情
     **/
    public static CityDTO getCity(String code) {
        return CacheUtil.get(CacheNames.CITY_KEY,CacheNames.CITY_CODE_KEY,code,() -> {
            R<CityDTO> r = SYSTEM_CLIENT.getCityByCode(code);
            return r.getData();
        });
    }

    /**
     * 通过CODE获取客户端信息
     *
     * @author itxinfei（心飞为你飞）
     * @param clientCode 客户端CODE
     * @return 客户端详情
     **/
    public static ClientDTO getClientByClientCode(String clientCode) {
        return CacheUtil.get(CacheNames.CLIENT_KEY,CacheNames.CLIENTCODE_KEY,clientCode,() -> {
            R<ClientDTO> r = SYSTEM_CLIENT.getClientByClientCode(clientCode);
            return r.getData();
        });
    }

    /**
     * 通过角色ID查询指定客户端的接口URL
     *
     * @author itxinfei（心飞为你飞）
     * @param roleIds 角色ID
     * @return URL列表
     **/
    public static List<String> getUrlsByRoleIds(List<Long> roleIds, String clientCode) {
        return CacheUtil.get(CacheNames.FUNCTION_KEY,CacheNames.URL_CLIENT_ROLE_KEY,clientCode+StringPool.COLON+roleIds,() -> {
            R<List<String>> r = SYSTEM_CLIENT.getUrlsByRoleIds(roleIds,clientCode);
            return r.getData();
        });
    }

    /**
     * 通过角色ID查询功能码（按钮级权限点，如 cdr:phone:plain）
     *
     * <p>与 URL 鉴权同源：tb_core_function.code + 角色关联。拿不到时按空列表处理
     * （调用方一律按"无权限"降级，宁可拒不可放）。</p>
     *
     * @author itxinfei（心飞为你飞）
     * @param roleIds 角色ID
     * @param clientCode 客户端CODE
     * @return 功能码列表
     **/
    public static List<String> getCodesByRoleIds(List<Long> roleIds, String clientCode) {
        if (Fc.isEmpty(roleIds) || Fc.isBlank(clientCode)) {
            return java.util.List.of();
        }
        return CacheUtil.get(CacheNames.FUNCTION_KEY,CacheNames.CODE_CLIENT_ROLE_KEY,clientCode+StringPool.COLON+roleIds,() -> {
            R<List<String>> r = SYSTEM_CLIENT.getCodesByRoleIds(roleIds,clientCode);
            return r.getData();
        });
    }

    /**
     * 按租户编码读取设置（config JSON）
     *
     * <p>外呼链路读录音告知音开关/音频文件用；角色权限变更与租户配置修改都会清空
     * {@link CacheNames#TENANT_KEY}，这里同命名空间，改配置后自动失效。</p>
     *
     * @author itxinfei（心飞为你飞）
     * @param tenantCode 租户编码
     * @return 设置内容；查不到返回空 Map
     **/
    public static java.util.Map<String, String> getTenantConfig(String tenantCode) {
        if (Fc.isBlank(tenantCode)) {
            return java.util.Map.of();
        }
        return CacheUtil.get(CacheNames.TENANT_KEY,CacheNames.TENANT_CONFIG_KEY,tenantCode,() -> {
            R<java.util.Map<String, String>> r = SYSTEM_CLIENT.getTenantConfig(tenantCode);
            return r.getData();
        });
    }

    /**
     * 通过角色ID获取指定客户端的所有菜单
     *
     * @author itxinfei（心飞为你飞）
     * @date 23:28 2020/11/5 0005
     * @param roleIds 角色ID
     */
    public static List<FunctionDTO> getMenuListByRole(List<Long> roleIds, String clientCode) {
        return CacheUtil.get(CacheNames.FUNCTION_KEY,CacheNames.MENU_CLIENT_ROLE_KEY,clientCode+StringPool.COLON+roleIds,() -> {
            R<List<FunctionDTO>> r = SYSTEM_CLIENT.getMenuListByRole(roleIds, clientCode, null);
            return r.getData();
        });
    }

    /**
     * 根据角色ID获取指定客户端的数据权限
     *
     * @author itxinfei（心飞为你飞）
     * @date 23:38 2020/11/5 0005
     * @param roleIds  角色ID
     * @return 数据权限列表
     */
    public static List<DataScopeDTO> getDataScopeByRole(List<Long> roleIds, String clientCode) {
        return CacheUtil.get(CacheNames.DATASCOPE_KEY,CacheNames.DATASCOPE_CLIENT_ROLE_KEY,clientCode+StringPool.COLON+roleIds,() -> {
            R<List<DataScopeDTO>> r = SYSTEM_CLIENT.getDataScopeByRole(roleIds,clientCode);
            return r.getData();
        });
    }

    /**
     * 通过角色ID获取角色名称
     *
     * @author itxinfei（心飞为你飞）
     * @date 23:38 2020/11/5 0005
     * @param roleIds  角色ID
     * @return 角色名称列表
     */
    public static List<String> getRoleNameByIds(List<Long> roleIds) {
        return CacheUtil.get(CacheNames.ROLE_KEY,CacheNames.ROLENAME_KEY,roleIds,() -> {
            R<List<String>> r = SYSTEM_CLIENT.getRoleNameByIds(roleIds);
            return r.getData();
        });
    }

    /**
     * 通过CODE获取租户信息
     *
     * @author itxinfei（心飞为你飞）
     * @param tenantCode 租户CODE
     * @return 租户信息
     **/
    public static TenantDTO getTenantByCode(String tenantCode) {
        return CacheUtil.get(CacheNames.TENANT_KEY,CacheNames.TENANT_CODE_KEY,tenantCode,() -> {
            R<TenantDTO> r = SYSTEM_CLIENT.getTenantByCode(tenantCode);
            return r.getData();
        });
    }

}