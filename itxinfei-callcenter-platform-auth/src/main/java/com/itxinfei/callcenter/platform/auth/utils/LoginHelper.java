package com.itxinfei.callcenter.platform.auth.utils;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import com.itxinfei.callcenter.platform.auth.exception.PlatformAuthException;
import com.itxinfei.callcenter.platform.auth.model.LoginUser;

/**
 * 登录态工具：替代 jpower 的 ShieldUtil。
 * 只做读写登录态与权限判定，不掺业务。
 */
public class LoginHelper {

    private static final String LOGIN_USER_KEY = "loginUser";

    private LoginHelper() {
    }

    /**
     * 写入登录态。登录成功时调用，会话与请求域同时写，避免同一请求内重复取会话。
     */
    public static void setLoginUser(LoginUser loginUser) {
        if (loginUser == null) {
            return;
        }
        StpUtil.getTokenSession().set(LOGIN_USER_KEY, loginUser);
        SaHolder.getStorage().set(LOGIN_USER_KEY, loginUser);
    }

    /**
     * 读取登录态，未登录返回 null。
     */
    public static LoginUser getLoginUser() {
        Object cached = SaHolder.getStorage().get(LOGIN_USER_KEY);
        if (cached instanceof LoginUser loginUser) {
            return loginUser;
        }
        if (!StpUtil.isLogin()) {
            return null;
        }
        SaSession session = StpUtil.getTokenSession();
        Object stored = session.get(LOGIN_USER_KEY);
        if (stored instanceof LoginUser loginUser) {
            SaHolder.getStorage().set(LOGIN_USER_KEY, loginUser);
            return loginUser;
        }
        return null;
    }

    /**
     * 取登录用户，未登录直接抛 401，用于必须登录的业务。
     */
    public static LoginUser requireLoginUser() {
        LoginUser loginUser = getLoginUser();
        if (loginUser == null) {
            throw new PlatformAuthException(401, "未登录或登录已过期");
        }
        return loginUser;
    }

    public static boolean isLogin() {
        return StpUtil.isLogin();
    }

    public static Long getUserId() {
        return requireLoginUser().getUserId();
    }

    public static String getUserName() {
        return requireLoginUser().getUserName();
    }

    /**
     * 租户ID：单租户阶段恒为 0，多租户开启后由登录态携带。
     */
    public static Long getTenantId() {
        Long tenantId = requireLoginUser().getTenantId();
        return tenantId == null ? 0L : tenantId;
    }

    public static void checkPermission(String permission) {
        StpUtil.checkPermission(permission);
    }

    public static boolean hasPermission(String permission) {
        return StpUtil.hasPermission(permission);
    }

    public static void logout() {
        StpUtil.logout();
    }
}
