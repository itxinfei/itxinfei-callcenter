package com.itxinfei.callcenter.resource.api.feign;

import com.itxinfei.callcenter.resource.api.dto.SmsRequestSingleDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.dto.SmsValidateDTO;
import com.itxinfei.callcenter.resource.api.dto.ValidateDTO;

import static com.itxinfei.callcenter.platform.constants.ReturnConstants.RECODE_SYSTEM;

/**
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class SmsClientFallback implements FallbackFactory<SmsClient> {
    @Override
    public SmsClient create(Throwable cause) {
        return new SmsClient() {

            @Override
            public R<Boolean> sendValidate(SmsValidateDTO smsValidateDTO) {
				CallcenterAssert.createException(CallcenterError.Rpc, RECODE_SYSTEM, cause.getMessage());
                return R.fail("短信发送失败");
            }

            @Override
            public R<Boolean> validate(ValidateDTO validateDTO) {
				CallcenterAssert.createException(CallcenterError.Rpc, RECODE_SYSTEM, cause.getMessage());
				return R.fail("短信验证失败");
            }

            @Override
            public R<Boolean> sendSingle(SmsRequestSingleDTO smsRequestSingleDTO) {
                return R.fail("短信发送失败");
            }
        };
    }
}
