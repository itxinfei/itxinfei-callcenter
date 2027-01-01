package com.itxinfei.callcenter.platform.auth.utils;

import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;

import java.util.Collections;
import java.util.Objects;

/**
 * 当前登陆用户信息<br/>
 * 当前用户未登陆可获取到匿名用户或白名单
 *
 * @author itxinfei（心飞为你飞）
 **/
@Slf4j
public class LoginUserContext {

    /**
     * 返回用户登录名
	 *
	 * @author itxinfei（心飞为你飞）
     **/
    public static String getLoginId() {
        UserInfo user = get();
        if (user == null){
            return StringPool.EMPTY;
        }
        return user.getLoginId();
    }

    /**
     * 返回用户ID
	 *
	 * @author itxinfei（心飞为你飞）
     * @return java.lang.String
     **/
    public static Long getUserId() {
        UserInfo user = get();
        if (user == null){
            return null;
        }
        return user.getUserId();
    }

    /**
     * 返回部门ID
	 *
	 * @author itxinfei（心飞为你飞）
     * @return java.lang.String
     **/
    public static Long getOrgId() {
        UserInfo user = get();
        if (user == null){
            return null;
        }
        return user.getOrgId();
    }

    /**
     * 返回用户名称
	 *
	 * @author itxinfei（心飞为你飞）
     * @return java.lang.String
     **/
    public static String getUserName() {
        UserInfo user = get();
        if (user == null){
            return StringPool.EMPTY;
        }
        return user.getUserName();
    }

    /**
     * 返回用户信息
     *
     * @author itxinfei（心飞为你飞）
     * @return 当前登录用户信息
     **/
    public static UserInfo get() {
        UserInfo user = ShieldUtil.getUser();

        if (Fc.isNull(user)){
            if (Fc.notNull(WebUtil.getRequest())){
                String header = Objects.requireNonNull(WebUtil.getRequest(), "未获取到HttpServletRequest").getHeader(TokenConstant.PASS_HEADER_NAME);
                if (Fc.isNotBlank(header)){
                    user = new UserInfo();

                    try { user.setClientCode(ShieldUtil.getClientCodeFromHeader()); }catch (Exception ignored){}
                    user.setLoginId(header);
                    user.setNickName(header);
                    user.setUserType(RoleConstant.ANONYMOUS_UESR_TYPE);
                    if (Fc.equals(header, RoleConstant.ANONYMOUS)){
                        user.setUserId(RoleConstant.ANONYMOUS_ID);
                        user.setIsSysUser(UserInfo.TABLE_USER_TYPE_CORE);
                        user.setUserName(RoleConstant.ANONYMOUS_NAME);
                        user.setRoleIds(Collections.singletonList(RoleConstant.ANONYMOUS_ID));
                    }else {
                        user.setUserId(0L);
                        user.setIsSysUser(UserInfo.TABLE_USER_TYPE_WHILT);
                        user.setUserName(header);
                    }
                }
            }
        }

        return user;
    }
}
