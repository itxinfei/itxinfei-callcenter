package com.itxinfei.callcenter.system.service.tenant.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictDao;
import com.itxinfei.callcenter.system.dbs.dao.org.CoreOrgDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.tenant.CoreTenantDao;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDict;
import com.itxinfei.callcenter.system.dbs.entity.org.CoreOrg;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRole;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleFunction;

import java.util.List;

/**
 * 租户平台数据本地删除器：本地多表删除必须在同一事务内完成，避免串行删除中途失败留下孤儿数据。
 * <p>不可回滚的远端数据（用户/岗位）由调用方经 RPC 先行删除，本组件只负责可回滚的本地表。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@RequiredArgsConstructor
public class TenantLocalDataRemover {

    private final CoreTenantDao tenantDao;
    private final CoreOrgDao orgDao;
    private final CoreRoleDao roleDao;
    private final CoreRoleFunctionDao roleFunctionDao;
    private final CoreDictDao dictDao;

    /**
     * 同一事务内删除租户的平台数据（部门/角色权限/角色/字典/租户主记录），任一步失败整体回滚。
     *
     * @param ids         待删租户ID
     * @param tenantCodes 待删租户编码
     * @return 租户主记录是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean remove(List<Long> ids, List<String> tenantCodes) {
        if (Fc.isNotEmpty(tenantCodes)) {
            orgDao.remove(Wrappers.getQueryWrapper().in(CoreOrg::getTenantCode, tenantCodes));
            List<Long> roleIds = roleDao.listIdByTenantCodes(tenantCodes);
            if (Fc.isNotEmpty(roleIds)) {
                roleFunctionDao.remove(Wrappers.getQueryWrapper().in(CoreRoleFunction::getRoleId, roleIds));
            }
            roleDao.remove(Wrappers.getQueryWrapper().in(CoreRole::getTenantCode, tenantCodes));
            dictDao.remove(Wrappers.getQueryWrapper().in(CoreDict::getTenantCode, tenantCodes));
        }
        return tenantDao.removeByIds(ids);
    }

}
