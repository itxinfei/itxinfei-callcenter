package com.itxinfei.callcenter.platform.auth.service;

import com.itxinfei.callcenter.platform.auth.exception.PlatformAuthException;
import com.itxinfei.callcenter.platform.auth.model.LoginUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 权限解析口径测试：登录态命中走本地、登录态缺失走 PermissionService、都没有必须报错而不是放过。
 */
class SaPermissionImplTest {

    private static LoginUser userWith(String loginIdUser, List<String> perms, List<String> roles) {
        LoginUser user = new LoginUser();
        user.setUserId(Long.parseLong(loginIdUser));
        user.setPermissions(perms);
        user.setRoles(roles);
        return user;
    }

    private static PermissionService remote() {
        return new PermissionService() {
            @Override
            public List<String> getMenuPermission(Long userId) {
                return List.of("menu:" + userId);
            }

            @Override
            public List<String> getRolePermission(Long userId) {
                return List.of("role:" + userId);
            }
        };
    }

    @Test
    void usesLocalPermissionsWhenLoginIdMatches() {
        LoginUser current = userWith("1001", List.of("upms:user:add"), List.of("admin"));
        SaPermissionImpl impl = new SaPermissionImpl(remote(), () -> current);

        assertEquals(List.of("upms:user:add"), impl.getPermissionList(1001, "login"));
        assertEquals(List.of("admin"), impl.getRoleList("1001", "login"));
    }

    @Test
    void fallsBackToPermissionServiceWhenLoginUserMissing() {
        SaPermissionImpl impl = new SaPermissionImpl(remote(), () -> null);

        assertEquals(List.of("menu:1001"), impl.getPermissionList("1001", "login"));
        assertEquals(List.of("role:1001"), impl.getRoleList("1001", "login"));
    }

    @Test
    void parsesTenantSuffixedLoginIdWhenFallingBack() {
        SaPermissionImpl impl = new SaPermissionImpl(remote(), () -> null);
        assertEquals(List.of("menu:2002"), impl.getPermissionList("2002-3", "login"));
    }

    @Test
    void throwsInsteadOfSilentlyAllowingWhenNoSource() {
        SaPermissionImpl impl = new SaPermissionImpl(null, () -> null);
        PlatformAuthException error = assertThrows(PlatformAuthException.class,
                () -> impl.getPermissionList("1001", "login"));
        assertEquals(500, error.getCode());
        assertTrue(error.getMessage().contains("权限来源未装配"));
    }
}
