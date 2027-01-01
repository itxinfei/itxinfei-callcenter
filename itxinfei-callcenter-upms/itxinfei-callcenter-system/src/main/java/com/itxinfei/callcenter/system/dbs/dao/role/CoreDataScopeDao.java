package com.itxinfei.callcenter.system.dbs.dao.role;


import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.common.enums.FunctionTypeEnum;
import com.itxinfei.callcenter.common.enums.YN01Enum;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.system.api.dto.DataScopeDTO;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreDataScopeMapper;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreDataScope;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunction;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleData;

import java.util.List;

/**
 * 数据权限数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CoreDataScopeDao extends CallcenterCrudService<CoreDataScopeMapper, CoreDataScope> {

	/**
	 * 根据角色获取数据权限
	 *
	 * @param roleIds 角色ID
	 * @param clientId 客户端ID
	 * @return 数据权限
	 */
	public List<DataScopeDTO> getDataScopeByRole(List<Long> roleIds, Long clientId, String menuCode) {
		return super.listAs(Wrappers.getQueryWrapper()
				.leftJoin(CoreFunction.class).on(CoreDataScope::getMenuId, CoreFunction::getId)
				.leftJoin(CoreRoleData.class).on(CoreRoleData::getDataId, CoreDataScope::getId)
				.eq(CoreFunction::getClientId, clientId)
				.eq(CoreFunction::getCode, menuCode)
				.eq(CoreFunction::getFunctionType, FunctionTypeEnum.MENU.getValue())
				.and(query-> {
					query.eq(CoreRoleData::getRoleId, roleIds)
							.or(CoreDataScope::getAllRole).eq(YN01Enum.Y.getValue());
				}), DataScopeDTO.class);
	}
}
