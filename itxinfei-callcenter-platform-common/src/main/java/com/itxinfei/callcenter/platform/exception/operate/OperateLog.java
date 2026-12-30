package com.itxinfei.callcenter.platform.exception.operate;

import cn.hutool.core.util.EnumUtil;
import com.alibaba.fastjson2.JSON;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.JoinPoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.itxinfei.callcenter.platform.exception.listener.OperateLogEvent;
import com.itxinfei.callcenter.platform.exception.model.OperateLogDTO;
import com.itxinfei.callcenter.platform.exception.utils.FieldCompletionUtil;
import com.itxinfei.callcenter.platform.util.user.model.UserDto;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.ObjectUtil;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;

/**
 * @author itxinfei
 * @date 2023/6/11 12:00 PM
 */
public class OperateLog {

    /**
     * 审计通道：logger 名固定 {@code AUDIT}，由 logback-audit.xml 单独落文件并保留 180 天。
     * <p>与应用日志分家是为了合规留痕——应用日志只留 30 天，「谁在什么时候改了什么」要能回溯更久。</p>
     */
    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("AUDIT");

    private final Logger log;

    private final UserDto userDto;


    public OperateLog(Class<?> clazz, UserDto userDto){
        this.log = LoggerFactory.getLogger(clazz);
        this.userDto = ObjectUtil.defaultIfNull(userDto, new UserDto());
    }

    public void info(final OperateInfo controllerLog){
        info(controllerLog, null, null, null);
    }

    public void info(final OperateInfo controllerLog, JoinPoint joinPoint, Object rvt, Exception e){

        try {
            OperateLogDTO operLog = new OperateLogDTO();
            StringBuilder builder = new StringBuilder("["+controllerLog.title()+"]");
            builder.append(" 记录操作日志==> ");
            // 获取当前的用户
            if (Fc.notNull(userDto)){
                builder.append(userDto.getUserName()).append("(id=").append(userDto.getUserId()).append(")");
            }

            builder.append("请求").append(WebUtil.getRequest().getRequestURI()).append("接口;");
            if (Fc.notNull(joinPoint)){
                builder.append("是否执行成功=").append(Fc.isNull(e)).append(";");
            }

            log.info(builder.toString());
            // 同一条留痕同步写审计文件（180 天），即使不入库也要有可追溯记录
            AUDIT_LOG.info(builder.toString());

            if (controllerLog.isSaveLog()){

                operLog.setStatus(com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessStatus.SUCCESS.ordinal());

                if (Fc.notNull(e)){
                    operLog.setStatus(com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessStatus.FAIL.ordinal());
                    operLog.setErrorMsg(StringUtils.substring(e.getMessage(), 0, 2000));
                }

                // 设置方法名称
                String className;
                String methodName;
                if (Fc.notNull(joinPoint)){
                    className = joinPoint.getTarget().getClass().getName();
                    methodName = joinPoint.getSignature().getName();
                }else {
                    className = new Throwable().getStackTrace()[2].getClassName();;
                    methodName = new Throwable().getStackTrace()[2].getMethodName();;
                }
                operLog.setMethodClass(className);
                operLog.setMethodName(methodName);
                operLog.setReturnContent(JSON.toJSONString(rvt));
                // 设置action动作
                if (EnumUtil.equalsIgnoreCase(controllerLog.businessType(), com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.OTHER.name())
                        && Fc.isNotBlank(controllerLog.businessOther())){
                    operLog.setBusinessType(controllerLog.businessOther());
                }else {
                    operLog.setBusinessType(controllerLog.businessType().name());
                }
                // 设置标题
                operLog.setTitle(controllerLog.title());

                // 处理设置注解上的参数
                if (controllerLog.isSaveRequestData()){
                    FieldCompletionUtil.requestInfo(operLog, WebUtil.getRequest());
                }

                operLog.setRecordId(controllerLog.recordId());
                operLog.setContent(controllerLog.content());

                FieldCompletionUtil.userInfo(operLog, userDto);

                SpringUtil.publishEvent(new OperateLogEvent(operLog));
            }
        } catch (Exception exp) {
            log.error("操作日志记录异常: {}", exp.getMessage());
        }

    }

}

