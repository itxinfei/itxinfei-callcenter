package com.itxinfei.callcenter.system.dbs.dao.role;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreRoleMenuMapper;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleMenu;

import java.util.List;

/**
 * 角色菜单数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CoreRoleMenuDao extends CallcenterCrudService<CoreRoleMenuMapper,CoreRoleMenu> {

	/**
	 * 根据角色ID删除
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param roleId 角色ID
	 **/
	public void removeRealByRoleId(Long roleId) {
		super.removeReal(Wrappers.getQueryWrapper().eq(CoreRoleMenu::getRoleId, roleId));
	}

	/**
	 * 根据角色ID查询顶级菜单ID
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param roleId 角色ID
	 * @return 菜单ID列表
	 **/
	public List<Long> queryMenuIdByRoleId(Long roleId) {
		return super.objListAs(Wrappers.getQueryWrapper()
				.select(CoreRoleMenu::getMenuId)
				.eq(CoreRoleMenu::getRoleId, roleId), Long.class);
	}
}
