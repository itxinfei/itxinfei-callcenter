package com.itxinfei.callcenter.user.service;

import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.user.dbs.entity.CoreUserRole;

import java.util.List;

/**
 * 用户角色关系
 *
 * @author itxinfei（心飞为你飞）
 **/
public interface CoreUserRoleService extends BaseService<CoreUserRole> {

    /**
     * 根据用户ID查询角色ID列表
     *
     * @author itxinfei（心飞为你飞）
     * @param userId 用户ID
     * @return 角色ID列表
     **/
    List<Long> queryRoleIds(Long userId);
}
