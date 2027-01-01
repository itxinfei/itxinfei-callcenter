package com.itxinfei.callcenter.user.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.user.dbs.dao.CoreUserRoleDao;
import com.itxinfei.callcenter.user.dbs.dao.mapper.CoreUserRoleMapper;
import com.itxinfei.callcenter.user.dbs.entity.CoreUserRole;
import com.itxinfei.callcenter.user.service.CoreUserRoleService;

import java.util.List;

/**
 * 用户角色
 *
 * @author itxinfei（心飞为你飞）
 **/
@Service
@RequiredArgsConstructor
public class CoreUserRoleServiceImpl extends BaseServiceImpl<CoreUserRoleMapper, CoreUserRole> implements CoreUserRoleService {

    public final CoreUserRoleDao coreUserRoleDao;

    @Override
    public List<Long> queryRoleIds(Long userId) {
        return coreUserRoleDao.queryRoleIds(userId);
    }
}
