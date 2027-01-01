package com.itxinfei.callcenter.system.service.role.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.enums.DataScopeTypeEnum;
import com.itxinfei.callcenter.common.enums.YN01Enum;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.system.api.dto.DataScopeDTO;
import com.itxinfei.callcenter.system.dbs.dao.client.CoreClientDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreDataScopeDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleDataDao;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreDataScopeMapper;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreDataScope;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRole;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleData;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.system.service.role.CoreDataScopeService;
import com.itxinfei.callcenter.system.vo.CoreDataScopeVO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.DATA_SCOPE_NOT_NULL;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_CLIENT;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.NOT_FOUND_DATA;

/**
 * 数据权限业务实现
 * 
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CoreDataScopeServiceImpl extends BaseServiceImpl<CoreDataScopeMapper, CoreDataScope> implements CoreDataScopeService {

	private final CoreDataScopeDao dataScopeDao;
    private final CoreRoleDataDao roleDataDao;
    private final CoreClientDao clientDao;
	private final CoreRoleDao coreRoleDao;

    @Override
    public Long create(CoreDataScope dataScope) {
		if (Fc.isBlank(dataScope.getScopeColumn())){
			dataScope.setScopeColumn(StringPool.ASTERISK);
		}
		if(Fc.isEmpty(dataScope.getScopeType())){
			dataScope.setScopeType(DataScopeTypeEnum.ALL.getValue());
		}
		if(Fc.isEmpty(dataScope.getAllRole())){
			dataScope.setScopeType(YN01Enum.N.getValue());
		}
		if (Fc.equals(dataScope.getScopeType(), DataScopeTypeEnum.CUSTOM.getValue())){
			CallcenterAssert.notEmpty(dataScope.getScopeValue(), CallcenterError.Arg,DATA_SCOPE_NOT_NULL);
		}

		CacheUtil.clear(CacheNames.DATASCOPE_KEY);

		dataScopeDao.save(dataScope);
        return dataScope.getId();
    }

    @Override
    public boolean roleDataScope(Long roleId, List<Long> dataIds) {
		CallcenterAssert.isTrue(coreRoleDao.existsByField(CoreRole::getId, roleId), CallcenterError.NotFind,NOT_FOUND_DATA);

		CacheUtil.clear(CacheNames.DATASCOPE_KEY);
		CacheUtil.clear(CacheNames.ROLE_KEY);

        roleDataDao.removeRealByRoleId(roleId);
        if (dataIds.size() > 0) {
            List<CoreRoleData> list = new ArrayList<>();
            dataIds.forEach(dataId -> {
				CoreRoleData roleData = new CoreRoleData();
                roleData.setDataId(dataId);
                roleData.setRoleId(roleId);
                list.add(roleData);
            });
            return roleDataDao.saveBatch(list);
        }

        return true;
    }

    @Override
    public List<DataScopeDTO> getDataScopeByRole(List<Long> roleIds, String clientCode) {
		Long clientId = clientDao.queryIdByCode(clientCode).orElseThrow(()->new CallcenterException(CallcenterError.NotFind.getCode(), NOT_FOUND_CLIENT));
        return dataScopeDao.getDataScopeByRole(roleIds, clientId, null);
    }

    @Override
    public List<DataScopeDTO> getDataScopeByRoleAndMenu(List<Long> roleIds, String menuCode) {
        List<DataScopeDTO> list = dataScopeDao.getDataScopeByRole(roleIds, null, menuCode);
        return list.stream().sorted(Comparator.comparingInt(DataScopeDTO::getAllRole)).collect(Collectors.toList());
    }

    @Override
    public Pg<CoreDataScopeVO> pgVO(Map<String, Object> map) {
        Pg<CoreDataScope> pg = pg(map);
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    @Override
    public List<CoreDataScopeVO> listByMenuIdVO(Long menuId) {
        return listByField(CoreDataScope::getMenuId, menuId).stream().map(this::toVO).toList();
    }

    private CoreDataScopeVO toVO(CoreDataScope row) {
        CoreDataScopeVO vo = new CoreDataScopeVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

}
