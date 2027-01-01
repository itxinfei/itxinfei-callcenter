package com.itxinfei.callcenter.platform.auth.utils;


import cn.hutool.core.codec.Base64Decoder;
import cn.hutool.core.collection.ListUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.auth.utils.constant.SecureConstant;
import com.itxinfei.callcenter.platform.constants.*;
import com.itxinfei.callcenter.platform.util.BeanUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;

import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.regex.Pattern;
import java.util.Objects;
import java.util.Optional;

/**
 * 系统鉴权信息获取工具
 *
 * @author itxinfei（心飞为你飞）
 **/
@Slf4j
public class ShieldUtil {

    /**
     * 租户编码格式：字母数字下划线中划线，最长 32 位
     */
    private static final Pattern TENANT_CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,32}$");

    /** Claims 请求级缓存键：同一请求多处读取（isRoot/getUserRole/getTenantCode…）只验签一次 */
    private static final String CLAIMS_ATTRIBUTE = ShieldUtil.class.getName() + ".CLAIMS";

    /**
     * 获取用户信息
     *
     * @return UserInfo
     */
    public static UserInfo getUser() {
        HttpServletRequest request = WebUtil.getRequest();
        if (Fc.isNull(request)) {
            return null;
        }
        String token = JwtUtil.getToken(request);
        if (Fc.isBlank(token)) {
            return null;
        }

		UserInfo userInfo = getUser(request);

        return userInfo;
    }

    public static UserInfo getUser(Claims claims) {
        UserInfo user = new UserInfo();
        if (Fc.notNull(claims)) {
            user = BeanUtil.toBean(claims, UserInfo.class);
			user.setUserId(Fc.toLong(claims.getId()));
        }
        return user.isEmpty()?null:user;
    }

    /**
     * 获取用户信息
     *
     * @param request request
     * @return UserInfo
     */
    public static UserInfo getUser(HttpServletRequest request) {
        return getUser(getClaims(request));
    }

    /**
     * 是否为超管
     *
     * @return boolean
     */
    public static boolean isRoot() {
        return Fc.contains(getUserRole(), RoleConstant.ROOT_ID);
    }

    /**
     * 获取用户id
     *
     * @return userId
     */
    public static Long getUserId() {
        UserInfo user = getUser();
        return (null == user) ? null : user.getUserId();
    }

    /**
     * 获取用户id
     * 没有抛错
     *
     * @return userId
     */
    public static Long getUserIdThrow() {
        UserInfo user = getUser();
        return Optional.ofNullable(user).orElseThrow(() -> new RuntimeException("用户未登录")).getUserId();
    }

    /**
     * 获取部门id
     *
     * @return orgId
     */
    public static Long getOrgId() {
        UserInfo user = getUser();
        return (null == user) ? null : user.getOrgId();
    }

    /**
     * 获取用户账号
     *
     * @return userAccount
     */
    public static String getLoginId() {
        UserInfo user = getUser();
        return Fc.isNull(user) ? StringPool.EMPTY : user.getLoginId();
    }

    /**
     * 获取用户名
     *
     * @return userName
     */
    public static String getUserName() {
        UserInfo user = getUser();
        return Fc.isNull(user) ? StringPool.EMPTY : user.getUserName();
    }

    /**
     * 获取用户角色
     *
     * @return userName
     */
    public static List<Long> getUserRole() {
        UserInfo user = getUser();
        if (Fc.isNull(user)) {
            return ListUtil.of(RoleConstant.ANONYMOUS_ID);
        }
        return user.getRoleIds();
    }

    /**
     * 获取租户ID
     *
     * @return tenantId
     */
    public static String getTenantCode() {
        return getTenantCode(WebUtil.getRequest());
    }

    /**
     * 获取租户ID
     *
     * @param request request
     * @return tenantId
     */
    public static String getTenantCode(HttpServletRequest request) {
        if (Fc.isNull(request)){
            log.warn("HttpServletRequest为空，无法获取当前租户");
            return StringPool.EMPTY;
        }

        UserInfo user = getUser(request);

        //先从当前登陆用户中获取租户编码，如果当前用户没有登陆则去参数里获取租户编码如果还没有则去header里去取
        if (Fc.isNull(user)){
            String tenantCode = StringPool.EMPTY;
            if (Fc.notNull(request)) {
                String code = request.getParameter(TokenConstant.TENANT_CODE);
                tenantCode = Fc.isBlank(code) ? request.getHeader(CallcenterConstants.HEADER_TENANT) : code;
            }
            //匿名来源的租户编码做格式约束，非法值按空处理，避免探测与脏数据进入查询
            if (Fc.isNotBlank(tenantCode) && !TENANT_CODE_PATTERN.matcher(StringUtil.cleanBlank(tenantCode)).matches()) {
                log.warn("非法租户编码已忽略，tenantCode：{}", tenantCode);
                return StringPool.EMPTY;
            }
            return tenantCode;
        }else {
            return user.getTenantCode();
        }
    }

    /**
     * 获取客户端id
     *
     * @return tenantId
     */
    public static String getClientCode() {
        UserInfo user = getUser();
        return Fc.isNull(user) ? StringPool.EMPTY : user.getClientCode();
    }

    /**
     * 获取Claims
     *
     * @param request request
     * @return Claims
     */
    public static Claims getClaims(HttpServletRequest request) {
        if (Fc.isNull(request)) {
            return null;
        }
        Object cached = request.getAttribute(CLAIMS_ATTRIBUTE);
        if (!Fc.isNull(cached)) {
            return (Claims) cached;
        }
        // 一个请求内 isRoot()/getUserRole()/getTenantCode() 会多处读取，JWT 验签只做一次
        Claims claims = JwtUtil.parseJwt(JwtUtil.getToken(request));
        if (!Fc.isNull(claims)) {
            request.setAttribute(CLAIMS_ATTRIBUTE, claims);
        }
        return claims;
    }

    /**
     * 客户端信息解码
     */
    public static String[] getClientInfo() {
        // 获取请求头客户端信息
        String header = Objects.requireNonNull(WebUtil.getRequest()).getHeader(SecureConstant.BASIC_HEADER_KEY);
        header = Fc.toStr(header).replace(SecureConstant.BASIC_HEADER_PREFIX_EXT, SecureConstant.BASIC_HEADER_PREFIX);
        if (!header.startsWith(SecureConstant.BASIC_HEADER_PREFIX)) {
            throw new IllegalArgumentException("请求头中没有客户端信息");
        }

        String decodeBasic = StringUtil.subAfter(header, SecureConstant.BASIC_HEADER_PREFIX,false);
        return extractClient(decodeBasic);
    }

    @SneakyThrows(UnsupportedEncodingException.class)
    public static String[] extractClient(String decodeBasic) {
        String token = new String(Base64Decoder.decode(decodeBasic.getBytes(CharsetKit.UTF_8)), CharsetKit.UTF_8);
        if (StringUtil.contains(token, CharPool.COLON) && !StringUtil.startWith(token,CharPool.COLON) && !StringUtil.endWith(token,CharPool.COLON)) {
            String[] clients = new String[]{
                    StringUtil.subBefore(token,StringPool.COLON,false),
                    StringUtil.subAfter(token,StringPool.COLON,false)};
            return clients;
        } else {
            throw new IllegalArgumentException("无效的基本身份验证令牌");
        }
    }

    /**
     * 获取请求头中的客户端Code
     */
    public static String getClientCodeFromHeader() {
        String[] tokens = getClientInfo();
        assert tokens.length == 2;
        return tokens[0];
    }

    /**
     * 请求期客户端编码：取自当前登录令牌（登录签发时已写入 clientCode）。
     *
     * <p>认证前的匿名请求没有令牌，仍须用 {@link #getClientCodeFromHeader()}；
     * 业务请求不再要求每个请求都携带 {@code itxinfei-callcenter-auth} 头。</p>
     */
    public static String getClientCodeFromToken() {
        UserInfo user = getUser();
        return Fc.isNull(user) ? null : user.getClientCode();
    }

    /**
     * 获取请求头中的客户端密钥
     */
    public static String getClientSecretFromHeader() {
        String[] tokens = getClientInfo();
        assert tokens.length == 2;
        return tokens[1];
    }

}
