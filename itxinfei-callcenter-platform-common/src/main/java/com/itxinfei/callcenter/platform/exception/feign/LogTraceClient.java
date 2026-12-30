package com.itxinfei.callcenter.platform.exception.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import com.itxinfei.callcenter.platform.constants.LogConstant;
import com.itxinfei.callcenter.platform.exception.model.ErrorLogDTO;
import com.itxinfei.callcenter.platform.exception.model.LoginLogDTO;
import com.itxinfei.callcenter.platform.exception.model.OperateLogDTO;
import com.itxinfei.callcenter.platform.feign.config.DynamicFeignConfig;
import com.itxinfei.callcenter.platform.rsp.R;

import static com.itxinfei.callcenter.platform.feign.config.DynamicFeignConfig.SERVICE_PARAM_NAME;

@FeignClient(
        name = LogConstant.ITXINFEI_CALLCENTER_LOG,
        contextId = "logTraceClient",
        configuration = DynamicFeignConfig.class,
        path = "/log"
)
public interface LogTraceClient {

    @PostMapping("/saveOperateLog")
    R<Boolean> saveOperateLog(
            @RequestParam(SERVICE_PARAM_NAME) String serviceName,
            @RequestBody OperateLogDTO operateLog
    );

    @PostMapping("/saveErrorLog")
    R<Boolean> saveErrorLog(
            @RequestParam(SERVICE_PARAM_NAME) String serviceName,
            @RequestBody ErrorLogDTO errorLogDto
    );

    @PostMapping("/saveLoginLog")
    R<Boolean> saveLoginLog(
            @RequestParam(SERVICE_PARAM_NAME) String serviceName,
            @RequestBody LoginLogDTO loginLog
    );

}

