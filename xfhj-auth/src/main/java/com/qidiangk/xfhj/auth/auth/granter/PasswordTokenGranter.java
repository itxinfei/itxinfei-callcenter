package com.qidiangk.xfhj.auth.auth.granter;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.auth.auth.AuthUserInfo;
import com.qidiangk.xfhj.auth.auth.TokenGranter;
import com.qidiangk.xfhj.auth.dto.TokenParameter;
import com.qidiangk.xfhj.user.api.cache.UserCache;
import com.qidiangk.xfhj.user.api.dto.CoreUserDTO;
import com.qidiangk.xfhj.user.api.dto.ValidatePasswordDTO;
import com.qidiangk.xfhj.user.api.feign.UserClient;

import static com.qidiangk.xfhj.auth.auth.granter.PasswordTokenGranter.GRANT_TYPE;


/**
 * 密码登录默认实现类
 *
 * @author mr.g
 **/
@Component(GRANT_TYPE)
@RequiredArgsConstructor
public class PasswordTokenGranter implements TokenGranter {

	public static final String GRANT_TYPE = "password";

	@Autowired(required = false)
	private AuthUserInfo authUserInfo;
	private final UserClient userClient;

	@Override
	public CoreUserDTO grant(TokenParameter tokenParameter) {
		String account = tokenParameter.getLoginId();
		String password = tokenParameter.getPassWord();
		String tenantCode = tokenParameter.getTenantCode();
		if (Fc.isNoneBlank(account, password)) {
			if (!Fc.isNull(authUserInfo)){
				return authUserInfo.getPasswordUserInfo(tokenParameter);
			}else {
				if (userClient.validatePassword(new ValidatePasswordDTO().setPassword(password).setAccount(account).setTenantCode(tenantCode))
						.getData()){
					return UserCache.getUserByLoginId(account, tenantCode);
				}
			}
		}
		return null;
	}

}

