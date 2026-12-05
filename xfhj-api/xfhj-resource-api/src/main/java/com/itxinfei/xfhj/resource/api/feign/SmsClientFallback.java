package com.itxinfei.xfhj.resource.api.feign;

import com.itxinfei.xfhj.resource.api.dto.SmsRequestSingleDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.exception.XfhjError;
import com.itxinfei.xfhj.platform.exception.XfhjAssert;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.resource.api.dto.SmsValidateDTO;
import com.itxinfei.xfhj.resource.api.dto.ValidateDTO;

import static com.itxinfei.xfhj.platform.constants.ReturnConstants.RECODE_SYSTEM;

/**
 * @author mr.g
 */
@Slf4j
@Component
public class SmsClientFallback implements FallbackFactory<SmsClient> {
    @Override
    public SmsClient create(Throwable cause) {
        return new SmsClient() {

            @Override
            public R<Boolean> sendValidate(SmsValidateDTO smsValidateDTO) {
				XfhjAssert.createException(XfhjError.Rpc, RECODE_SYSTEM, cause.getMessage());
                return R.fail("短信发送失败");
            }

            @Override
            public R<Boolean> validate(ValidateDTO validateDTO) {
				XfhjAssert.createException(XfhjError.Rpc, RECODE_SYSTEM, cause.getMessage());
				return R.fail("短信验证失败");
            }

            @Override
            public R<Boolean> sendSingle(SmsRequestSingleDTO smsRequestSingleDTO) {
                return R.fail("短信发送失败");
            }
        };
    }
}
