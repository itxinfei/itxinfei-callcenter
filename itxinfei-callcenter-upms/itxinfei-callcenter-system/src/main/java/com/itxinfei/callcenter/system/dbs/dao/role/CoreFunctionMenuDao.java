package com.itxinfei.callcenter.system.dbs.dao.role;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreFunctionMenuMapper;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunctionMenu;

import java.util.List;

/**
 * 功能菜单数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CoreFunctionMenuDao extends CallcenterCrudService<CoreFunctionMenuMapper, CoreFunctionMenu> {

	/**
	 * 根据菜单ID查询功能ID
	 *
	 * @param menuId 菜单ID
	 * @return 功能ID列表
	 */
	public List<Long> listFunctionId(Long menuId) {
		return super.objListAs(Wrappers.getQueryWrapper()
				.select(CoreFunctionMenu::getFunctionId)
				.eq(CoreFunctionMenu::getMenuId, menuId), Long.class);
	}

	/**
	 * 根据菜单ID删除
	 *
	 * @param menuId 菜单ID
	 */
	public void removeByMenuId(Long menuId) {
		super.removeReal(Wrappers.getQueryWrapper().eq(CoreFunctionMenu::getMenuId, menuId));
	}

	/**
	 * 根据功能ID删除
	 *
	 * @param ids 功能ID列表
	 */
	public void removeRealByFunctionId(List<Long> ids) {
		super.removeReal(Wrappers.getQueryWrapper().in(CoreFunctionMenu::getFunctionId, ids));
	}
}
