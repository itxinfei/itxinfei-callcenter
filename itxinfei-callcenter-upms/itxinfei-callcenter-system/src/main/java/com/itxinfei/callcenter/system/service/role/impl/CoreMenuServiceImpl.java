package com.itxinfei.callcenter.system.service.role.impl;

import cn.hutool.core.util.NumberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.system.dbs.dao.client.CoreClientDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionMenuDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreTopMenuDao;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreTopMenuMapper;
import com.itxinfei.callcenter.system.dbs.entity.client.CoreClient;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunctionMenu;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreTopMenu;
import com.itxinfei.callcenter.system.service.role.CoreMenuService;
import com.itxinfei.callcenter.system.vo.CoreTopMenuVO;
import com.itxinfei.callcenter.system.vo.MenuClientVO;
import com.itxinfei.callcenter.system.vo.MenuSelectVO;
import com.itxinfei.callcenter.system.vo.MenuVO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_CLIENT;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_LOGIN;

/**
 * 顶部菜单实现类
 * 
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CoreMenuServiceImpl extends BaseServiceImpl<CoreTopMenuMapper, CoreTopMenu> implements CoreMenuService {

    private final CoreTopMenuDao menuDao;
    private final CoreFunctionMenuDao functionMenuDao;
    private final CoreClientDao clientDao;

    private final String ROLE_MENU_ID = "select menu_id from tb_core_role_menu where role_id in ({})";

    @Override
    public List<Long> listFunctionId(Long menuId) {
        return functionMenuDao.listFunctionId(menuId);
    }

    @Override
    public boolean saveFunction(Long menuId, List<Long> functions) {
        functionMenuDao.removeByMenuId(menuId);

        if (Fc.isEmpty(functions)){
            return true;
        }

        List<CoreFunctionMenu> functionMenuList = new ArrayList<>();
        functions.forEach(id->{
			CoreFunctionMenu functionMenu = new CoreFunctionMenu();
            functionMenu.setFunctionId(id);
            functionMenu.setMenuId(menuId);
            functionMenuList.add(functionMenu);
        });
        return functionMenuDao.addBatchSomeColumn(functionMenuList);
    }

    @Override
    public List<MenuVO> roleMenu() {
        CallcenterAssert.notNull(ShieldUtil.getUserId(), CallcenterError.Auth, NOT_LOGIN);

		Optional<Long> clientId = clientDao.queryIdByCode(ShieldUtil.getClientCode());
		return menuDao.listMenuByClientIdRoleId(clientId.orElseThrow(()->new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT)), ShieldUtil.isRoot() ? null : ShieldUtil.getUserRole());
    }

    @Override
    public List<MenuClientVO> selectList(Long clientId) {
        CallcenterAssert.notNull(ShieldUtil.getUserId(), CallcenterError.Auth, NOT_LOGIN);
        return menuDao.selectList(clientId, ShieldUtil.isRoot() ? null : ShieldUtil.getUserRole());
    }

	@Override
	public Long create(CoreTopMenu topMenu) {
		topMenu.setId(null);
		CallcenterAssert.notTrue(menuDao.existsByField(CoreTopMenu::getCode,topMenu.getCode()),CallcenterError.Business, CODE_EXIST);

		topMenu.setStatus(Fc.toBoolean(topMenu.getStatus(), Boolean.TRUE));
		topMenu.setSortNum(Fc.toInt(topMenu.getSortNum(), 1));
		menuDao.save(topMenu);
		return topMenu.getId();
	}

	@Override
	public boolean editById(CoreTopMenu topMenu) {
		CallcenterAssert.notTrue(menuDao.existsByCodeNeId(topMenu.getCode(), topMenu.getId()), CallcenterError.Business, CODE_EXIST);
		return menuDao.updateAllById(topMenu);
	}

	@Override
	public boolean updateStatusById(Long id, Boolean status) {
		return menuDao.switchById(id, status);
	}

	@Override
	public List<MenuSelectVO> clientMenu() {
		List<MenuClientVO> menuList = selectList(null);
		List<CoreClient> coreClients = clientDao.list();

		return coreClients.stream().map(client -> {
			MenuSelectVO menuSelectVO = new MenuSelectVO()
					.setName(client.getName())
					.setId(client.getId())
					.setChildren(menuList.stream().filter(topMenu -> NumberUtil.equals(topMenu.getClientId(),client.getId())).toList());

			menuSelectVO.setHasChildren(Fc.isNotEmpty(menuSelectVO.getChildren()));
			return menuSelectVO;
		}).toList();
	}

	@Override
	public Pg<CoreTopMenuVO> pgVO(Map<String, Object> map) {
		Pg<CoreTopMenu> pg = pg(map);
		return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
	}

	private CoreTopMenuVO toVO(CoreTopMenu row) {
		CoreTopMenuVO vo = new CoreTopMenuVO();
		BeanUtils.copyProperties(row, vo);
		return vo;
	}

}
