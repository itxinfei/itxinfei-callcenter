package com.itxinfei.callcenter.platform.auth.utils;

import cn.hutool.core.util.URLUtil;
import io.jsonwebtoken.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.NonNull;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.auth.utils.JwtSecrets;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.platform.util.StringUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;

import javax.crypto.spec.SecretKeySpec;
import java.security.Key;
import java.util.Date;
import java.util.Map;

/**
 * JWT TOKEN 工具
 *
 * @author itxinfei（心飞为你飞）
 */
public class JwtUtil {

    /**
     * token前缀长度
     **/
    public static Integer AUTH_LENGTH = TokenConstant.TOKEN_PREFIX.length()+1;

    /**
     * 解析令牌
     *
     * @author itxinfei（心飞为你飞）
     * @param token 令牌
     * @return 令牌解析结果
     */
    public static Claims parseJwt(@NonNull String token) {

        if(Fc.isBlank(token)){
            return null;
        }

        try {
            return Jwts.parser()
				.verifyWith(new SecretKeySpec(JwtSecrets.key(), SignatureAlgorithm.HS256.getJcaName()))
					.build()
					.parseSignedClaims(token)
					.getPayload();
        } catch (ExpiredJwtException e) {
            // 过期令牌：等同无效
            return null;
        } catch (JwtException e) {
            // 篡改签名、畸形结构、算法不匹配等一律按无效令牌处理；
            // 不能把解析异常上抛，否则会穿透到网关/全局处理器变成 502 并回显内部信息
            return null;
        }
    }

    /**
     * 解析获取最后的令牌
     *
     * @author itxinfei（心飞为你飞）
     * @param authToken 令牌
     * @return 去掉前缀后的令牌
     **/
    public static String parsingToken(@NonNull String authToken) {
        if (StringUtil.isNotBlank(authToken) && authToken.length() > AUTH_LENGTH && authToken.startsWith(TokenConstant.TOKEN_PREFIX)) {
            authToken = authToken.substring(AUTH_LENGTH);
            return authToken;
        }
        return StringPool.EMPTY;
    }

    /**
     * 从Web中获取令牌
     *
     * @author itxinfei（心飞为你飞）
     * @param request ServletRequest
     * @return 令牌
     */
    public static String getToken(HttpServletRequest request) {
        if (Fc.isNull(request)) {
            return null;
        }

        String auth = request.getHeader(CallcenterConstants.AUTH_HEADER);
        if (StringUtil.isNotBlank(auth)) {
            return parsingToken(auth);
        }

        AuthProperties properties = SpringUtil.getBean(AuthProperties.class);
        if (Fc.notNull(properties) && properties.getCookie()){
            String cookieVal = WebUtil.getCookieVal(request,CallcenterConstants.AUTH_HEADER);
            if (Fc.isNotBlank(cookieVal)){
                return cookieVal;
            }
        }

        String parameter = request.getParameter(CallcenterConstants.AUTH_HEADER);
        if (StringUtil.isNotBlank(parameter)) {
            return URLUtil.decode(parameter);
        }

        return StringPool.EMPTY;
    }

    /**
     * 创建令牌
     *
     * @author itxinfei（心飞为你飞）
     * @param param 令牌参数
     * @param expire 过期时间
     * @return 令牌
     */
    public static String createJwt(Map<String, Object> param, long expire) {
        SignatureAlgorithm signatureAlgorithm = SignatureAlgorithm.HS256;

        long nowMillis = System.currentTimeMillis();
        Date now = new Date(nowMillis);

        //生成签名密钥
        Key signingKey = new SecretKeySpec(JwtSecrets.key(), signatureAlgorithm.getJcaName());

        //添加构成JWT的类
        JwtBuilder builder = Jwts.builder().setHeaderParam("Type", "JsonWebToken")
                .signWith(signatureAlgorithm, signingKey);

        //设置JWT参数
        param.forEach(builder::claim);

        Date exp = new Date(nowMillis + expire * 1000);
        builder.expiration(exp).notBefore(now);
		builder.id(Fc.toStr(param.get("id")));

        return builder.compact();
    }

}
