package com.itxinfei.callcenter.auth.auth.granter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.throwable.BusinessException;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.auth.auth.AuthUserInfo;
import com.itxinfei.callcenter.auth.auth.TokenGranter;
import com.itxinfei.callcenter.auth.dto.TokenParameter;
import com.itxinfei.callcenter.auth.utils.TokenUtil;
import com.itxinfei.callcenter.resource.api.dto.ValidateDTO;
import com.itxinfei.callcenter.resource.api.feign.SmsClient;
import com.itxinfei.callcenter.user.api.cache.UserCache;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;

import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.VALIDATE_SMS_CODE;
import static com.itxinfei.callcenter.auth.auth.granter.PhoneTokenGranter.GRANT_TYPE;


/**
 * 手机号登录默认实现类
 *
 * @author itxinfei（心飞为你飞）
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
                CallcenterAssert.notNull(result, CallcenterError.Business, "用户不存在");
                return result;
            }
        }
        return null;
    }

}
