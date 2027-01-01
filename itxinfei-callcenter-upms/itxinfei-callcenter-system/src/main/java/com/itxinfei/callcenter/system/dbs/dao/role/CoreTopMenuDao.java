package com.itxinfei.callcenter.system.dbs.dao.role;

import com.mybatisflex.core.util.UpdateEntity;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.common.enums.YN01Enum;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreTopMenuMapper;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreTopMenu;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleMenu;
import com.itxinfei.callcenter.system.vo.MenuClientVO;
import com.itxinfei.callcenter.system.vo.MenuVO;

import java.util.List;

/**
 * 顶部菜单数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CoreTopMenuDao extends CallcenterCrudService<CoreTopMenuMapper, CoreTopMenu> {

	/**
	 * 根据编号和去除的ID判断是否存在
	 *
	 * @param code 编码
	 * @return 是否存在
	 */
	public boolean existsByCodeNeId(String code, Long id) {
		return super.exists(Wrappers.getQueryWrapper().eq(CoreTopMenu::getCode, code).ne(CoreTopMenu::getId, id));
	}

	/**
	 * 启用或禁用
	 *
	 * @param id ID
	 * @param status 状态
	 * @return 是否成功
	 */
	public boolean switchById(Long id, Boolean status) {
		return super.updateById(UpdateEntity.of(CoreTopMenu.class).setId(id).setStatus(status));
	}

	/**
	 * 获取角色菜单
	 *
	 * @param clientId 客户端ID
	 * @param roleIds 角色ID列表
	 * @return 角色菜单
	 */
	public List<MenuClientVO> selectList(Long clientId, List<Long> roleIds) {
		return super.listAs(Wrappers.getQueryWrapper()
				.select(CoreTopMenu::getId, CoreTopMenu::getName, CoreTopMenu::getClientId)
				.leftJoin(CoreRoleMenu.class, Fc.isNotEmpty(roleIds)).on(CoreRoleMenu::getMenuId, CoreTopMenu::getId)
				.eq(CoreTopMenu::getClientId, clientId, Fc.notNull(clientId))
				.in(CoreRoleMenu::getRoleId, roleIds, Fc.isNotEmpty(roleIds)),
				MenuClientVO.class);
	}

	/**
	 * 获取菜单
	 *
	 * @param clientId 客户端ID
	 * @param roleIds 角色ID列表
	 * @return 菜单
	 */
	public List<MenuVO> listMenuByClientIdRoleId(Long clientId, List<Long> roleIds) {
		return super.listAs(Wrappers.getQueryWrapper()
				.select(CoreTopMenu::getId, CoreTopMenu::getName, CoreTopMenu::getCode, CoreTopMenu::getIcon, CoreTopMenu::getRouter)
				.eq(CoreTopMenu::getStatus, YN01Enum.Y.getValue())
				.eq(CoreTopMenu::getClientId, clientId)
				.leftJoin(CoreRoleMenu.class, Fc.isNotEmpty(roleIds)).on(CoreRoleMenu::getMenuId, CoreTopMenu::getId)
				.in(CoreRoleMenu::getRoleId, roleIds, Fc.isNotEmpty(roleIds))
				.orderBy(CoreTopMenu::getSortNum).asc(), MenuVO.class);
	}
}
