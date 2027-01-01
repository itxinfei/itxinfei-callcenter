package com.itxinfei.callcenter.system.service.role;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreTopMenu;
import com.itxinfei.callcenter.system.vo.CoreTopMenuVO;
import com.itxinfei.callcenter.system.vo.MenuClientVO;
import com.itxinfei.callcenter.system.vo.MenuSelectVO;
import com.itxinfei.callcenter.system.vo.MenuVO;

import java.util.List;
import java.util.Map;

/**
 * 顶部菜单服务接口
 * 
 * @author itxinfei（心飞为你飞）
 */
public interface CoreMenuService extends BaseService<CoreTopMenu> {

    /**
     * 查询顶部菜单关联的左侧一级菜单ID
     * 
     * @author itxinfei（心飞为你飞）
     * @param menuId 顶部菜单ID
     * @return 一级菜单ID列表
     */
    List<Long> listFunctionId(Long menuId);

    /**
     * 保存关联的一级菜单
     * 
     * @author itxinfei（心飞为你飞）
     * @param menuId 顶部菜单ID
     * @param functions 功能ID列表
     * @return 是否保存成功
     */
    boolean saveFunction(Long menuId, List<Long> functions);

    /**
     * 查询当前登录用户的顶部菜单
     * 
     * @author itxinfei（心飞为你飞）
     * @return 顶部菜单列表
     */
    List<MenuVO> roleMenu();

    /**
     * 通过客户端ID查询登录用户的顶级菜单
     * 
     * @author itxinfei（心飞为你飞）
     * @param clientId 客户端ID
     * @return 顶级菜单列表
     */
    List<MenuClientVO> selectList(Long clientId);

	/**
	 * 创建菜单
	 * @param topMenu 菜单信息
	 * @return 菜单ID
	 */
	Long create(CoreTopMenu topMenu);

	/**
	 * 修改菜单
	 * @param topMenu 菜单信息
	 * @return 是否成功
	 */
	boolean editById(CoreTopMenu topMenu);

	/**
	 * 修改菜单状态
	 * @param id 菜单ID
	 * @param status 状态
	 * @return 是否成功
	 */
	boolean updateStatusById(Long id, Boolean status);

	/**
	 * 客户端顶级菜单
	 * @return 客户端菜单列表
	 */
	List<MenuSelectVO> clientMenu();

	/**
	 * 菜单分页列表（DEC-17 出参）
	 *
	 * @author itxinfei（心飞为你飞）
	 * @param map 查询条件
	 * @return Pg&lt;CoreTopMenuVO&gt; 分页结果
	 */
	Pg<CoreTopMenuVO> pgVO(Map<String, Object> map);
}
