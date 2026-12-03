package com.itxinfei.xfhj.auth.auth.granter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.exception.throwable.BusinessException;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.auth.auth.AuthUserInfo;
import com.itxinfei.xfhj.auth.auth.TokenGranter;
import com.itxinfei.xfhj.auth.dto.TokenParameter;
import com.itxinfei.xfhj.auth.utils.TokenUtil;
import com.itxinfei.xfhj.resource.api.dto.ValidateDTO;
import com.itxinfei.xfhj.resource.api.feign.SmsClient;
import com.itxinfei.xfhj.user.api.cache.UserCache;
import com.itxinfei.xfhj.user.api.dto.CoreUserDTO;

import static com.itxinfei.xfhj.platform.constants.JpowerConstants.VALIDATE_SMS_CODE;
import static com.itxinfei.xfhj.auth.auth.granter.PhoneTokenGranter.GRANT_TYPE;


/**
 * 手机号登录默认实现类
 *
 * @author mr.g
 */
@Component(GRANT_TYPE)
public class PhoneTokenGranter implements TokenGranter {

    public static final String GRANT_TYPE = "phone";

    @Autowired(required = false)
    private AuthUserInfo authUserInfo;
    @Autowired
    private SmsClient smsClient;

    @Override
    public CoreUserDTO grant(TokenParameter tokenParameter) {
        String phone = tokenParameter.getPhone();
        String phoneCode = tokenParameter.getPhoneCode();
        String tenantCode = tokenParameter.getTenantCode();
        if (!smsClient.validate(new ValidateDTO().setCode(VALIDATE_SMS_CODE).setPhone(phone).setPhoneCode(phoneCode)).isStatus()){
            throw new BusinessException(TokenUtil.PHONE_NOT_CORRECT);
        }

        if (Fc.isNotBlank(phone)) {

            if (!Fc.isNull(authUserInfo)){
                return authUserInfo.getPhoneUserInfo(tokenParameter);
            }else {
				CoreUserDTO result = UserCache.getUserByPhone(phone,tenantCode);
                JpowerAssert.notNull(result, JpowerError.Business, "用户不存在");
                return result;
            }
        }
        return null;
    }

}
