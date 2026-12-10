package com.itxinfei.xfhj.log.controller.api;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.xfhj.platform.exception.model.ErrorLogDTO;
import com.itxinfei.xfhj.platform.exception.model.OperateLogDTO;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.platform.util.BeanUtil;
import com.itxinfei.xfhj.log.dbs.entity.LogError;
import com.itxinfei.xfhj.log.dbs.entity.LogOperate;
import com.itxinfei.xfhj.log.service.ErrorLogService;
import com.itxinfei.xfhj.log.service.OperateLogService;

import static com.itxinfei.xfhj.platform.feign.config.DynamicFeignConfig.SERVICE_PARAM_NAME;

/**
 * @author mr.g
 */
@Hidden
@RestController
@RequestMapping("/log")
@RequiredArgsConstructor
public class LogClientController{

    private final ErrorLogService errorLogService;
    private final OperateLogService operateLogService;

    /**
     * 保存操作日志
     * @param operateLog 操作日志
     */
    @PostMapping("/saveOperateLog")
    public R<Boolean> saveOperateLog(@RequestParam(SERVICE_PARAM_NAME) String serviceName,
                                     @RequestBody OperateLogDTO operateLog){
        LogOperate logOperate = BeanUtil.copyProperties(operateLog, LogOperate.class);
        // serviceName 既是 DynamicFeignConfig 的选服务依据，也记进日志来源
        logOperate.setServerName(serviceName);
        return R.status(operateLogService.save(logOperate));
    }

    /**
     * 保存错误日志
     * @author mr.g
     * @param errorLog 错误日志
     */
    @PostMapping("/saveErrorLog")
    public R<Boolean> saveErrorLog(@RequestParam(SERVICE_PARAM_NAME) String serviceName,
                                   @RequestBody ErrorLogDTO errorLog){
        LogError logError = BeanUtil.copyProperties(errorLog, LogError.class);
        logError.setServerName(serviceName);
        return R.status(errorLogService.save(logError));
    }
}
