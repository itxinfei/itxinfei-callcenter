package com.itxinfei.callcenter.platform.auth.service;

import cn.dev33.satoken.stp.StpInterface;
import cn.hutool.core.collection.CollUtil;
import com.itxinfei.callcenter.platform.auth.exception.PlatformAuthException;
import com.itxinfei.callcenter.platform.auth.model.LoginUser;
import com.itxinfei.callcenter.platform.auth.utils.LoginHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Sa-Token 的权限数据源实现：优先用登录态里已加载的权限，缺失时回落到 PermissionService。
 * 和 RuoYi 的 SaPermissionImpl 同构，差别只在登录ID口径（此处不带租户后缀）。
 */
public class SaPermissionImpl implements StpInterface {

    private final PermissionService permissionService;
    private final Supplier<LoginUser> currentUserSupplier;

    public SaPermissionImpl() {
        this(null, LoginHelper::getLoginUser);
    }

    public SaPermissionImpl(PermissionService permissionService) {
        this(permissionService, LoginHelper::getLoginUser);
    }

    public SaPermissionImpl(PermissionService permissionService, Supplier<LoginUser> currentUserSupplier) {
        this.permissionService = permissionService;
        this.currentUserSupplier = currentUserSupplier;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return resolve(loginId, LoginUser::getPermissions, PermissionService::getMenuPermission);
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return resolve(loginId, LoginUser::getRoles, PermissionService::getRolePermission);
    }

    private List<String> resolve(Object loginId,
                                 Function<LoginUser, Collection<String>> localExtractor,
                                 BiFunction<PermissionService, Long, Collection<String>> remoteExtractor) {
        LoginUser current = currentUserSupplier == null ? null : currentUserSupplier.get();
        if (current != null && current.loginId().equals(String.valueOf(loginId))) {
            Collection<String> local = localExtractor.apply(current);
            if (CollUtil.isNotEmpty(local)) {
                return new ArrayList<>(local);
            }
        }
        if (permissionService == null) {
            throw new PlatformAuthException(500, "权限来源未装配：请实现 PermissionService 或在登录态中携带权限");
        }
        Collection<String> remote = remoteExtractor.apply(permissionService, resolveUserId(loginId));
        return remote == null ? new ArrayList<>() : new ArrayList<>(remote);
    }

    private Long resolveUserId(Object loginId) {
        String raw = String.valueOf(loginId);
        // 登录ID格式为 userId[-tenantId]，多租户开启后带租户后缀，取前缀才是用户ID
        int separator = raw.lastIndexOf('-');
        String userIdPart = separator < 0 ? raw : raw.substring(0, separator);
        try {
            return Long.parseLong(userIdPart);
        } catch (NumberFormatException e) {
            throw new PlatformAuthException(500, "登录ID格式错误: " + raw);
        }
    }
}
