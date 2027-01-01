package com.itxinfei.callcenter.system.service.tenant;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.dbs.entity.tenant.CoreTenant;
import com.itxinfei.callcenter.system.vo.CoreTenantVO;
import com.itxinfei.callcenter.system.vo.SelectVO;
import com.itxinfei.callcenter.system.vo.TenantCreateVO;
import com.itxinfei.callcenter.system.vo.TenantInfoVO;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 租户服务接口
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface TenantService extends BaseService<CoreTenant> {

    /**
     * 根据ID修改信息
     * 
     * @author itxinfei（心飞为你飞）
     * @param tenant 租户信息
     * @return boolean 是否修改成功
     */
    @Override
    boolean updateById(CoreTenant tenant);

	/**
     * 根据ID删除信息
     *
     * @author itxinfei（心飞为你飞）
     * @param ids 租户ID
     * @return boolean 是否删除成功
     */
    boolean removeByIds(List<Long> ids);

    /**
     * 新增信息
     * 
     * @author itxinfei（心飞为你飞）
     * @param tenant 租户信息
     * @return boolean 是否新增成功
     */
    Long save(TenantCreateVO tenant);

    /**
     * 租户授权配置
     * 
     * @author itxinfei（心飞为你飞）
     * @param ids 租户ID
     * @param accountNumber 额度
     * @param expireTime 过期时间
     * @return boolean 是否配置成功
     */
    boolean setting(List<Long> ids, Integer accountNumber, Date expireTime);

    /**
     * 查询租户得设置
     *
     * @author itxinfei（心飞为你飞）
     * @param id
     * @return java.util.Map<java.lang.String,java.lang.String>
     **/
    Map<String, String> config(Long id);

    /**
     * 按租户编码查询设置（供外呼链路读录音告知音开关等配置，调用方需自行缓存）
     *
     * @author itxinfei（心飞为你飞）
     * @param tenantCode 租户编码
     * @return 设置内容；租户不存在返回空 Map
     **/
    Map<String, String> configByCode(String tenantCode);

    /**
     * 租户设置
     *
     * @author itxinfei（心飞为你飞）
     * @param id 租户ID
     * @param config 设置内容
     * @return boolean 是否成功
     **/
    boolean updateConfig(Long id, Map<String, String> config);

	/**
     * 根据条件查询
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return 租户分页数据
     **/
    Pg<CoreTenant> pageByMap(Map<String, Object> map);

    /**
     * 根据条件查询（DEC-17 出参）
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return Pg&lt;CoreTenantVO&gt; 租户分页数据
     **/
    Pg<CoreTenantVO> pageByMapVO(Map<String, Object> map);

	/**
	 * 下拉列表
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param tenantName 租户名称
	 * @return 下拉选项
	 **/
	List<SelectVO> select(String tenantName);

	/**
	 * 根据域名查询租户信息
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param domain 域名
	 * @return 租户信息
	 **/
	TenantInfoVO queryByDomain(String domain);
}
