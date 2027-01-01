package com.itxinfei.callcenter.system.dbs.dao.role;


import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreRoleFunctionMapper;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunction;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleFunction;
import com.itxinfei.callcenter.system.vo.RoleFunctionVO;

import java.util.ArrayList;
import java.util.List;

/**
 * 角色功能数据访问对象
 * 
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CoreRoleFunctionDao extends CallcenterCrudService<CoreRoleFunctionMapper, CoreRoleFunction> {

    /**
     * 保存权限
     *
     * @author itxinfei（心飞为你飞）
     * @param functionIds 功能ID
     * @param roleId 角色ID
     * @return 是否存在
     **/
    public Boolean saveFunctions(List<Long> functionIds, Long roleId) {
        List<CoreRoleFunction> roleFunctions = new ArrayList<>();
        functionIds.stream().distinct().toList().forEach(functionId -> {
            CoreRoleFunction roleFunction = new CoreRoleFunction();
            roleFunction.setFunctionId(functionId);
            roleFunction.setRoleId(roleId);
            roleFunctions.add(roleFunction);
        });

        return super.saveBatch(roleFunctions);
    }

	/**
	 * 根据角色ID查询权限
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param roleId 角色ID
	 * @return 角色权限列表
	 **/
	public List<RoleFunctionVO> selectRoleFunctionByRoleId(Long roleId) {
		return super.listAs(Wrappers.getQueryWrapper()
				.select(CoreRoleFunction::getRoleId, CoreRoleFunction::getFunctionId, CoreRoleFunction::getFunctionName)
				.select(CoreFunction::getUrl)
				.leftJoin(CoreFunction.class).on(CoreRoleFunction::getFunctionId, CoreFunction::getId)
				.eq(CoreRoleFunction::getRoleId, roleId), RoleFunctionVO.class);
	}

	/**
	 * 根据角色ID删除权限
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param roleId 角色ID
	 **/
	public void removeRealByRoleId(Long roleId) {
		super.removeReal(Wrappers.getQueryWrapper().eq(CoreRoleFunction::getRoleId, roleId));
	}

	/**
	 * 根据功能ID删除权限
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param ids 功能ID
	 **/
	public void removeRealByFunctionId(List<Long> ids) {
		super.removeReal(Wrappers.getQueryWrapper().in(CoreRoleFunction::getFunctionId, ids));
	}

	public List<Long> listFunctionIdByRole(List<Long> roleIds) {
		return super.objListAs(Wrappers.getQueryWrapper()
					.select(CoreRoleFunction::getFunctionId)
					.in(CoreRoleFunction::getRoleId, roleIds), Long.class);
	}
}
