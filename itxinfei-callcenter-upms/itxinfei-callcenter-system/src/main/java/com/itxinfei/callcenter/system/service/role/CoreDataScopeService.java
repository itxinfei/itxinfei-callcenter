package com.itxinfei.callcenter.system.service.role;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.api.dto.DataScopeDTO;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreDataScope;
import com.itxinfei.callcenter.system.vo.CoreDataScopeVO;

import java.util.List;
import java.util.Map;

/**
 * 数据权限业务
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface CoreDataScopeService extends BaseService<CoreDataScope> {

    /**
     * 保存数据权限
     * 
     * @author itxinfei（心飞为你飞）
     * @param dataScope 数据权限bean
     * @return 是否保存成功
     */
    Long create(CoreDataScope dataScope);

    /**
     * 给角色设置数据权限
     * 
     * @author itxinfei（心飞为你飞）
     * @param roleId 角色ID
     * @param dataIds 数据权限ID列表
     * @return 是否设置成功
     */
    boolean roleDataScope(Long roleId, List<Long> dataIds);

    /**
     * 根据角色ID查询所有拥有权限的数据权限
     * 
     * @author itxinfei（心飞为你飞）
     * @param roleIds 角色ID列表
     * @param clientCode 客户端编码
     * @return 数据权限列表
     */
    List<DataScopeDTO> getDataScopeByRole(List<Long> roleIds, String clientCode);

    /**
     * 查询角色下一个菜单的数据权限
     * 
     * @author itxinfei（心飞为你飞）
     * @param roleIds 角色ID列表
     * @param menuCode 菜单编码
     * @return 数据权限列表
     */
    List<DataScopeDTO> getDataScopeByRoleAndMenu(List<Long> roleIds, String menuCode);

    /**
     * 分页查询（DEC-17 出参）
     *
     * @author itxinfei（心飞为你飞）
     * @param map 查询条件
     * @return Pg&lt;CoreDataScopeVO&gt; 分页结果
     */
    Pg<CoreDataScopeVO> pgVO(Map<String, Object> map);

    /**
     * 按菜单ID查询数据权限（DEC-17 出参）
     *
     * @author itxinfei（心飞为你飞）
     * @param menuId 菜单ID
     * @return List&lt;CoreDataScopeVO&gt; 数据权限列表
     */
    List<CoreDataScopeVO> listByMenuIdVO(Long menuId);
}
