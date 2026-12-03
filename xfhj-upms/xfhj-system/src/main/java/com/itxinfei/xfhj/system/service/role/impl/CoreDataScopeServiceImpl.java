package com.itxinfei.xfhj.system.service.role.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.xfhj.common.constants.CacheNames;
import com.itxinfei.xfhj.common.enums.DataScopeTypeEnum;
import com.itxinfei.xfhj.common.enums.YN01Enum;
import com.itxinfei.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.exception.JpowerException;
import com.itxinfei.xfhj.platform.redis.cache.CacheUtil;
import com.itxinfei.xfhj.platform.constants.StringPool;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.system.api.dto.DataScopeDTO;
import com.itxinfei.xfhj.system.dbs.dao.client.CoreClientDao;
import com.itxinfei.xfhj.system.dbs.dao.role.CoreDataScopeDao;
import com.itxinfei.xfhj.system.dbs.dao.role.CoreRoleDao;
import com.itxinfei.xfhj.system.dbs.dao.role.CoreRoleDataDao;
import com.itxinfei.xfhj.system.dbs.dao.role.mapper.CoreDataScopeMapper;
import com.itxinfei.xfhj.system.dbs.entity.function.CoreDataScope;
import com.itxinfei.xfhj.system.dbs.entity.role.CoreRole;
import com.itxinfei.xfhj.system.dbs.entity.role.CoreRoleData;
import com.itxinfei.xfhj.system.service.role.CoreDataScopeService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import static com.itxinfei.xfhj.common.constants.ServiceCodeConstants.DATA_SCOPE_NOT_NULL;
import static com.itxinfei.xfhj.common.constants.ServiceCodeConstants.NOT_FOUND_CLIENT;
import static com.itxinfei.xfhj.common.constants.ServiceCodeConstants.NOT_FOUND_DATA;

/**
 * 数据权限业务实现
 * 
 * @author mr.g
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
			JpowerAssert.notEmpty(dataScope.getScopeValue(), JpowerError.Arg,DATA_SCOPE_NOT_NULL);
		}

		CacheUtil.clear(CacheNames.DATASCOPE_KEY);

		dataScopeDao.save(dataScope);
        return dataScope.getId();
    }

    @Override
    public boolean roleDataScope(Long roleId, List<Long> dataIds) {
		JpowerAssert.isTrue(coreRoleDao.existsByField(CoreRole::getId, roleId), JpowerError.NotFind,NOT_FOUND_DATA);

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
		Long clientId = clientDao.queryIdByCode(clientCode).orElseThrow(()->new JpowerException(JpowerError.NotFind.getCode(), NOT_FOUND_CLIENT));
        return dataScopeDao.getDataScopeByRole(roleIds, clientId, null);
    }

    @Override
    public List<DataScopeDTO> getDataScopeByRoleAndMenu(List<Long> roleIds, String menuCode) {
        List<DataScopeDTO> list = dataScopeDao.getDataScopeByRole(roleIds, null, menuCode);
        return list.stream().sorted(Comparator.comparingInt(DataScopeDTO::getAllRole)).collect(Collectors.toList());
    }

}
