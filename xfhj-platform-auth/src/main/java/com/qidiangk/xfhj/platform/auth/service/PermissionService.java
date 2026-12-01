package com.qidiangk.xfhj.platform.auth.service;

import java.util.Collection;

/**
 * 权限来源 SPI：Sa-Token 的 StpInterface 实现通过它取权限，换框架只换实现。
 * 迁移期由 upms 模块用 jpower 的 tb_core_function 实现，正式期用 sys_menu 实现。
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
