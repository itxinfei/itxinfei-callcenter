package com.itxinfei.callcenter.resource.api.feign;

import com.itxinfei.callcenter.resource.api.dto.SmsRequestSingleDTO;
import com.itxinfei.callcenter.resource.api.dto.SmsValidateDTO;
import com.itxinfei.callcenter.resource.api.dto.ValidateDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.platform.rsp.R;

/**
 * 短信客户端
 *
 * @author itxinfei
 */
@FeignClient(value = AppConstant.ITXINFEI_CALLCENTER_RESOURCE, fallbackFactory = SmsClientFallback.class, path = "/feign/resource/sms")
public interface SmsClient {

    /**
     * 发送验证码
     *
     * @author itxinfei
     * @param smsValidateDTO 参数
     **/
    @PostMapping(value = "/sendValidate",produces =  MediaType.APPLICATION_JSON_VALUE)
	R<Boolean> sendValidate(@RequestBody SmsValidateDTO smsValidateDTO);

    /**
     * 验证码验证
     *
     * @author itxinfei
     * @param validateDTO 参数
     **/
    @PostMapping(value = "/validate",produces =  MediaType.APPLICATION_JSON_VALUE)
	R<Boolean> validate(@RequestBody ValidateDTO validateDTO);

    /**
     * 发送短信
     *
     * @author itxinfei
     * @param smsRequestSingleDTO 参数
     **/
    @PostMapping(value = "/sendSingle",produces =  MediaType.APPLICATION_JSON_VALUE)
    R<Boolean> sendSingle(@RequestBody SmsRequestSingleDTO smsRequestSingleDTO);
}
