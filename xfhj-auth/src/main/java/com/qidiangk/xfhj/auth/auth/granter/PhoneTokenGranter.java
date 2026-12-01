package com.qidiangk.xfhj.auth.auth.granter;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.qidiangk.xfhj.platform.exception.JpowerError;
import com.qidiangk.xfhj.platform.exception.throwable.BusinessException;
import com.qidiangk.xfhj.platform.exception.JpowerAssert;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.auth.auth.AuthUserInfo;
import com.qidiangk.xfhj.auth.auth.TokenGranter;
import com.qidiangk.xfhj.auth.dto.TokenParameter;
import com.qidiangk.xfhj.auth.utils.TokenUtil;
import com.qidiangk.xfhj.resource.api.dto.ValidateDTO;
import com.qidiangk.xfhj.resource.api.feign.SmsClient;
import com.qidiangk.xfhj.user.api.cache.UserCache;
import com.qidiangk.xfhj.user.api.dto.CoreUserDTO;

import static com.qidiangk.xfhj.platform.constants.JpowerConstants.VALIDATE_SMS_CODE;
import static com.qidiangk.xfhj.auth.auth.granter.PhoneTokenGranter.GRANT_TYPE;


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
