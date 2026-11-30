package com.qidiangk.xfhj.resource.api.feign;

import com.qidiangk.xfhj.resource.api.dto.SmsRequestSingleDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import com.qidiangk.xfhj.platform.exception.JpowerError;
import com.qidiangk.xfhj.platform.exception.JpowerAssert;
import com.qidiangk.xfhj.platform.rsp.R;
import com.qidiangk.xfhj.resource.api.dto.SmsValidateDTO;
import com.qidiangk.xfhj.resource.api.dto.ValidateDTO;

import static com.qidiangk.xfhj.platform.constants.ReturnConstants.RECODE_SYSTEM;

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
				JpowerAssert.createException(JpowerError.Rpc, RECODE_SYSTEM, cause.getMessage());
                return R.fail("短信发送失败");
            }

            @Override
            public R<Boolean> validate(ValidateDTO validateDTO) {
				JpowerAssert.createException(JpowerError.Rpc, RECODE_SYSTEM, cause.getMessage());
				return R.fail("短信验证失败");
            }

            @Override
            public R<Boolean> sendSingle(SmsRequestSingleDTO smsRequestSingleDTO) {
                return R.fail("短信发送失败");
            }
        };
    }
}
