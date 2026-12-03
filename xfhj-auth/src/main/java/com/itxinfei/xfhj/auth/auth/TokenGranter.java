package com.itxinfei.xfhj.auth.auth;

import com.itxinfei.xfhj.auth.dto.TokenParameter;
import com.itxinfei.xfhj.user.api.dto.CoreUserDTO;

/**
 * 授权认证统一接口
 *
 * @author mr.g
 **/
public interface TokenGranter {

	/**
	 * 获取用户信息
	 *
	 * @param tokenParameter 授权参数
	 * @return UserInfo
	 */
	CoreUserDTO grant(TokenParameter tokenParameter) ;

}
