package com.itxinfei.callcenter.platform.auth.service;

import java.util.Collection;

/**
 * 权限来源 SPI：Sa-Token 的 StpInterface 实现通过它取权限，换框架只换实现。
 * 当前仓库未提供实现，仅在 Sa-Token 引擎启用、且业务模块给出实现后接管权限来源。
 */
public interface PermissionService {

    /**
     * 用户的菜单/按钮/接口权限标识
     */
    Collection<String> getMenuPermission(Long userId);

    /**
     * 用户的角色标识
     */
    Collection<String> getRolePermission(Long userId);
}
