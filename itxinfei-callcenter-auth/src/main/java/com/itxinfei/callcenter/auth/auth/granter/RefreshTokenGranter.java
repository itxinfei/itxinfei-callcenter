package com.itxinfei.callcenter.auth.auth.granter;

import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.auth.auth.AuthUserInfo;
import com.itxinfei.callcenter.auth.auth.TokenGranter;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.auth.utils.TokenUtil;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;

import static com.itxinfei.callcenter.auth.auth.granter.RefreshTokenGranter.GRANT_TYPE;

/**
 * 刷新token默认实现类
 *
 * @author itxinfei（心飞为你飞）
 **/
@Component(GRANT_TYPE)
public class RefreshTokenGranter implements TokenGranter {

	public static final String GRANT_TYPE = "refresh_token";

	@Autowired(required = false)
	private AuthUserInfo authUserInfo;

	/** 用于校验 refresh token 的服务端登记（退出/改密后删除，旧令牌立即失效） */
	@Autowired
	private RedisService redisService;

	@Override
	public CoreUserDTO grant(TokenParameter tokenParameter) {
		String grantType = tokenParameter.getGrantType();
		String refreshToken = tokenParameter.getRefreshToken();
		//业务扩展字段
		String userType = tokenParameter.getUserType();
		if (Fc.isNoneBlank(grantType, refreshToken) && grantType.equals(TokenConstant.REFRESH_TOKEN)) {
			Claims claims = JwtUtil.parseJwt(refreshToken);
			if (Fc.isNull(claims)){
				throw new CallcenterException(HttpStatus.PROXY_AUTHENTICATION_REQUIRED.value(), TokenUtil.TOKEN_EXPIRED);
			}
			String tokenType = Fc.toStr(claims.get(TokenConstant.TOKEN_TYPE));
			if (tokenType.equals(TokenConstant.REFRESH_TOKEN)) {
				Long userId = Fc.toLong(claims.get(TokenConstant.USER_ID));
				// 服务端登记校验：无记录或已被更新（退出/改密/被新登录覆盖）时拒绝，不再无限续期
				Object cached = redisService.valueOps().get(CacheNames.TOKEN_REFRESH_KEY + userId);
				if (Fc.isBlank(Fc.toStr(cached)) || !refreshToken.equals(Fc.toStr(cached))) {
					throw new CallcenterException(HttpStatus.PROXY_AUTHENTICATION_REQUIRED.value(), TokenUtil.TOKEN_EXPIRED);
				}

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
