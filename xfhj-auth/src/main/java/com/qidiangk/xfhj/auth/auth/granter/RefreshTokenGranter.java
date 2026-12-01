package com.qidiangk.xfhj.auth.auth.granter;

import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import com.qidiangk.xfhj.auth.auth.AuthUserInfo;
import com.qidiangk.xfhj.auth.auth.TokenGranter;
import com.qidiangk.xfhj.auth.dto.TokenParameter;
import com.qidiangk.xfhj.auth.utils.TokenUtil;
import com.qidiangk.xfhj.platform.auth.utils.JwtUtil;
import com.qidiangk.xfhj.platform.exception.JpowerException;
import com.qidiangk.xfhj.platform.constants.TokenConstant;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.user.api.cache.UserCache;
import com.qidiangk.xfhj.user.api.dto.CoreUserDTO;

import static com.qidiangk.xfhj.auth.auth.granter.RefreshTokenGranter.GRANT_TYPE;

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
