package com.itxinfei.callcenter.auth.auth;

import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;

/**
 * 授权认证统一接口
 *
 * @author itxinfei（心飞为你飞）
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
