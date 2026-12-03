package com.itxinfei.xfhj.platform.exception.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import com.itxinfei.xfhj.platform.constants.LogConstant;
import com.itxinfei.xfhj.platform.exception.model.ErrorLogDTO;
import com.itxinfei.xfhj.platform.exception.model.OperateLogDTO;
import com.itxinfei.xfhj.platform.feign.config.DynamicFeignConfig;
import com.itxinfei.xfhj.platform.rsp.R;

import static com.itxinfei.xfhj.platform.feign.config.DynamicFeignConfig.SERVICE_PARAM_NAME;

@FeignClient(
        name = LogConstant.JPOWER_LOG,
        contextId = "logTraceClient",
        configuration = DynamicFeignConfig.class,
        path = "/log"
)
public interface LogTraceClient {

    @PostMapping("/saveOperateLog")
    R<Long> saveOperateLog(
            @RequestParam(SERVICE_PARAM_NAME) String serviceName,
            @RequestBody OperateLogDTO operateLog
    );

    @PostMapping("/saveErrorLog")
    R<Long> saveErrorLog(
            @RequestParam(SERVICE_PARAM_NAME) String serviceName,
            @RequestBody ErrorLogDTO errorLogDto
    );

}

