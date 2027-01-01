package com.itxinfei.callcenter.system.service.role;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleFunction;
import com.itxinfei.callcenter.system.vo.RoleFunctionSaveVO;
import com.itxinfei.callcenter.system.vo.RoleFunctionVO;

import java.util.List;

/**
 * 角色功能服务接口
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface CoreRoleFunctionService extends BaseService<CoreRoleFunction> {

    /**
     * 通过角色ID查询权限菜单
     * 
     * @author itxinfei（心飞为你飞）
     * @param roleId 角色ID
     * @return 角色功能映射列表
     */
    List<RoleFunctionVO> selectRoleFunctionByRoleId(Long roleId);

	/**
	 * 保存权限
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param roleFunctionSaveVO 数据
	 * @return 保存结果
	 */
	boolean addRoleFunctions(RoleFunctionSaveVO roleFunctionSaveVO);
}
