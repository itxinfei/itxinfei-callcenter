package com.itxinfei.xfhj.auth.auth.granter;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.auth.auth.AuthUserInfo;
import com.itxinfei.xfhj.auth.auth.TokenGranter;
import com.itxinfei.xfhj.auth.dto.TokenParameter;
import com.itxinfei.xfhj.user.api.cache.UserCache;
import com.itxinfei.xfhj.user.api.dto.CoreUserDTO;
import com.itxinfei.xfhj.user.api.dto.ValidatePasswordDTO;
import com.itxinfei.xfhj.user.api.feign.UserClient;

import static com.itxinfei.xfhj.auth.auth.granter.PasswordTokenGranter.GRANT_TYPE;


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

