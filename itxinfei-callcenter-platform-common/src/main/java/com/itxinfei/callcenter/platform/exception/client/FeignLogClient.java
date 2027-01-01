package com.itxinfei.callcenter.platform.exception.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.itxinfei.callcenter.platform.constants.LogConstant;
import com.itxinfei.callcenter.platform.exception.feign.LogTraceClient;
import com.itxinfei.callcenter.platform.exception.model.ErrorLogDTO;
import com.itxinfei.callcenter.platform.exception.model.LoginLogDTO;
import com.itxinfei.callcenter.platform.exception.model.OperateLogDTO;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.ExceptionUtil;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 日志处理器：调用 itxinfei-callcenter-log 的日志跟踪接口落库
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@RequiredArgsConstructor
public class FeignLogClient implements LogClient {

    private final LogTraceClient logTraceClient;

    /**
     * 保存操作日志
     *
     * @author itxinfei（心飞为你飞）
     * @param operateLog 操作日志
     */
    @Override
    public void saveOperateLog(OperateLogDTO operateLog) {
        try {
            R<Boolean> r = logTraceClient.saveOperateLog(LogConstant.getInstance().getCallcenterLog(), operateLog);
            if (Fc.isNull(r) || !r.isStatus()){
                log.error("操作日志保存失败={}",r);
            }
        }catch (Exception e){
            log.error("操作日志保存失败={}", ExceptionUtil.getMessage(e));
        }
    }

    /**
     * 保存错误日志
     *
     * @author itxinfei（心飞为你飞）
     * @param errorLog 错误日志
     */
    @Override
    public void saveErrorLog(ErrorLogDTO errorLog) {
        if (!isSaveError(errorLog)){
            log.error("保存错误日志接口错误={}",errorLog);
            return;
        }

        try {
            R<Boolean> r = logTraceClient.saveErrorLog(LogConstant.getInstance().getCallcenterLog(), errorLog);
            if (Fc.isNull(r) || !r.isStatus()){
                log.error("错误日志保存失败={}", r);
            }
        }catch (Exception e){
            log.error("错误日志保存失败={}", ExceptionUtil.getMessage(e));
        }
    }

    /**
     * 保存登录日志
     *
     * @param loginLog 登录日志
     */
    @Override
    public void saveLoginLog(LoginLogDTO loginLog) {
        try {
            R<Boolean> r = logTraceClient.saveLoginLog(LogConstant.getInstance().getCallcenterLog(), loginLog);
            if (Fc.isNull(r) || !r.isStatus()){
                log.error("登录日志保存失败={}", r);
            }
        } catch (Exception e){
            log.error("登录日志保存失败={}", ExceptionUtil.getMessage(e));
        }
    }

    public boolean isSaveError(ErrorLogDTO errorLog){
        if (Fc.equalsValue(errorLog.getServerName(), LogConstant.getInstance().getCallcenterLog()) &&
                Fc.equalsValue(errorLog.getUrl(),"/log/saveErrorLog")){
            return false;
        }
        return true;
    }
}

