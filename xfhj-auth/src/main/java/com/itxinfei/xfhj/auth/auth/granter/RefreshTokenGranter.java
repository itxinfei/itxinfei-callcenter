package com.itxinfei.xfhj.auth.auth.granter;

import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.auth.auth.AuthUserInfo;
import com.itxinfei.xfhj.auth.auth.TokenGranter;
import com.itxinfei.xfhj.auth.dto.TokenParameter;
import com.itxinfei.xfhj.auth.utils.TokenUtil;
import com.itxinfei.xfhj.platform.auth.utils.JwtUtil;
import com.itxinfei.xfhj.platform.exception.JpowerException;
import com.itxinfei.xfhj.platform.constants.TokenConstant;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.user.api.cache.UserCache;
import com.itxinfei.xfhj.user.api.dto.CoreUserDTO;

import static com.itxinfei.xfhj.auth.auth.granter.RefreshTokenGranter.GRANT_TYPE;

/**
 * 刷新token默认实现类
 *
 * @author mr.g
 **/
@Component(GRANT_TYPE)
public class RefreshTokenGranter implements TokenGranter {

	public static final String GRANT_TYPE = "refresh_token";

	@Autowired(required = false)
	private AuthUserInfo authUserInfo;

	@Override
	public CoreUserDTO grant(TokenParameter tokenParameter) {
		String grantType = tokenParameter.getGrantType();
		String refreshToken = tokenParameter.getRefreshToken();
		//业务扩展字段
		String userType = tokenParameter.getUserType();
		if (Fc.isNoneBlank(grantType, refreshToken) && grantType.equals(TokenConstant.REFRESH_TOKEN)) {
			Claims claims = JwtUtil.parseJwt(refreshToken);
			if (Fc.isNull(claims)){
				throw new JpowerException(HttpStatus.PROXY_AUTHENTICATION_REQUIRED.value(), TokenUtil.TOKEN_EXPIRED);
			}
			String tokenType = Fc.toStr(claims.get(TokenConstant.TOKEN_TYPE));
			if (tokenType.equals(TokenConstant.REFRESH_TOKEN)) {
				Long userId = Fc.toLong(claims.get(TokenConstant.USER_ID));

				if (!Fc.isNull(authUserInfo)){
					return authUserInfo.getRefreshUserInfo(userType,userId);
				}else {
					return UserCache.getById(userId);
				}
			}
		}
		return null;
	}

}
