package com.qidiangk.xfhj.auth.auth.granter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.qidiangk.xfhj.platform.exception.throwable.BusinessException;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.auth.auth.AuthUserInfo;
import com.qidiangk.xfhj.auth.auth.TokenGranter;
import com.qidiangk.xfhj.auth.dto.TokenParameter;
import com.qidiangk.xfhj.user.api.dto.CoreUserDTO;

import static com.qidiangk.xfhj.auth.auth.granter.OtherCodeTokenGranter.GRANT_TYPE;


/**
 * 第三方Code登录
 *
 * @author mr.g
 **/
@Slf4j
@Component(GRANT_TYPE)
public class OtherCodeTokenGranter implements TokenGranter {
    public static final String GRANT_TYPE = "otherCode";

    @Autowired(required = false)
    private AuthUserInfo authUserInfo;

    @Override
    public CoreUserDTO grant(TokenParameter tokenParameter) {
        String otherCode = tokenParameter.getOtherCode();
        String tenantCode = tokenParameter.getTenantCode();
        if (Fc.isNotBlank(otherCode)) {

            if (!Fc.isNull(authUserInfo)){
                return authUserInfo.getOtherCodeUserInfo(tokenParameter);
            }else {
//                TbCoreUser result = UserCache.getUserByCode(otherCode,tenantCode);
//                return AuthUtil.toUserInfo(result);
                throw new BusinessException("暂不支持第三方验证码登录");
            }

        }
        return null;
    }

}
