package com.itxinfei.callcenter.log.controller.api;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.exception.model.ErrorLogDTO;
import com.itxinfei.callcenter.platform.exception.model.LoginLogDTO;
import com.itxinfei.callcenter.platform.exception.model.OperateLogDTO;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.BeanUtil;
import com.itxinfei.callcenter.log.dbs.entity.LogError;
import com.itxinfei.callcenter.log.dbs.entity.LogLogin;
import com.itxinfei.callcenter.log.dbs.entity.LogOperate;
import com.itxinfei.callcenter.log.service.ErrorLogService;
import com.itxinfei.callcenter.log.service.LoginLogService;
import com.itxinfei.callcenter.log.service.OperateLogService;

import static com.itxinfei.callcenter.platform.feign.config.DynamicFeignConfig.SERVICE_PARAM_NAME;

/**
 * @author itxinfei（心飞为你飞）
 */
@Hidden
@RestController
@RequestMapping("/log")
@RequiredArgsConstructor
public class LogClientController{

    private final ErrorLogService errorLogService;
    private final OperateLogService operateLogService;
    private final LoginLogService loginLogService;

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
     * @author itxinfei（心飞为你飞）
     * @param errorLog 错误日志
     */
    @PostMapping("/saveErrorLog")
    public R<Boolean> saveErrorLog(@RequestParam(SERVICE_PARAM_NAME) String serviceName,
                                   @RequestBody ErrorLogDTO errorLog){
        LogError logError = BeanUtil.copyProperties(errorLog, LogError.class);
        logError.setServerName(serviceName);
        return R.status(errorLogService.save(logError));
    }

    /**
     * 保存登录日志
     * @param loginLog 登录日志（账号、IP、结果）
     */
    @PostMapping("/saveLoginLog")
    public R<Boolean> saveLoginLog(@RequestParam(SERVICE_PARAM_NAME) String serviceName,
                                   @RequestBody LoginLogDTO loginLog){
        LogLogin logLogin = BeanUtil.copyProperties(loginLog, LogLogin.class);
        logLogin.setServerName(serviceName);
        return R.status(loginLogService.save(logLogin));
    }
}
