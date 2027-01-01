package com.itxinfei.callcenter.platform.exception.aspectj;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import com.itxinfei.callcenter.platform.exception.operate.OperateInfo;
import com.itxinfei.callcenter.platform.exception.operate.OperateLog;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.user.UserConfig;
import com.itxinfei.callcenter.platform.util.Fc;

import java.lang.reflect.Method;

/**
 * 操作日志记录处理
 *
 * @author itxinfei（心飞为你飞）
 **/
@Aspect
@RequiredArgsConstructor
public class OperateLogAspect {

    private final UserConfig userConfig;

    /**
     * 用于SpEL表达式解析.
     */
    private final SpelExpressionParser parser = new SpelExpressionParser();
    /**
     * 用于获取方法参数定义名字.
     */
    private final DefaultParameterNameDiscoverer nameDiscoverer = new DefaultParameterNameDiscoverer();


    /**
     * 配置织入点
     * itxinfei（心飞为你飞）
     * @param
     * @return void
     **/
    @Pointcut("@annotation(com.itxinfei.callcenter.platform.exception.annotation.OperateLog)")
    public void logPointCut(){
    }

    /**
     * 处理完请求后执行
     * @param joinPoint 切点
     */
    @AfterReturning(returning="rvt",pointcut = "logPointCut()")
    public void doAfterReturning(JoinPoint joinPoint,Object rvt){
        // 获得注解
        com.itxinfei.callcenter.platform.exception.annotation.OperateLog controllerLog = getAnnotationLog(joinPoint);
        if (Fc.isNull(controllerLog)) {
            return;
        }
        handleLog(copyOperateLog(controllerLog), joinPoint, rvt, null);
    }

    /**
     * 拦截异常操作
     * @param joinPoint 切点
     * @param e 异常
     */
    @AfterThrowing(value = "logPointCut()", throwing = "e")
    public void doAfterThrowing(JoinPoint joinPoint, Exception e){
        // 获得注解
        com.itxinfei.callcenter.platform.exception.annotation.OperateLog controllerLog = getAnnotationLog(joinPoint);

        if (Fc.isNull(controllerLog) || !controllerLog.isErrorSaveLog()) {
            return;
        }
        handleLog(copyOperateLog(controllerLog), joinPoint, null, e);
    }

    protected void handleLog(final OperateInfo operateInfo, final JoinPoint joinPoint, Object rvt, final Exception e){
        final OperateLog log = new OperateLog(joinPoint.getTarget().getClass(), userConfig.queryUser());
        operateInfo.recordId(generateKeyBySpEL(operateInfo.recordId(),joinPoint));
        operateInfo.content(generateKeyBySpEL(operateInfo.content(),joinPoint));
        log.info(operateInfo,joinPoint,rvt,e);
    }

    /**
     * 是否存在注解，如果存在就获取
     */
    private com.itxinfei.callcenter.platform.exception.annotation.OperateLog getAnnotationLog(JoinPoint joinPoint) {
        Signature signature = joinPoint.getSignature();
        MethodSignature methodSignature = (MethodSignature) signature;
        Method method = methodSignature.getMethod();

        if (method != null) {
            return AnnotationUtils.getAnnotation(method, com.itxinfei.callcenter.platform.exception.annotation.OperateLog.class);
        }
        return null;
    }

    public String generateKeyBySpEL(String spELString, JoinPoint joinPoint) {
        if (Fc.isBlank(spELString)){
            return StringPool.EMPTY;
        }
        MethodSignature methodSignature = (MethodSignature) joinPoint.getSignature();
        String[] paramNames = nameDiscoverer.getParameterNames(methodSignature.getMethod());
        // 编译期未保留参数名（无 debug 信息）时拿不到名字，直接放弃而不是抛异常影响主流程
        if (Fc.isEmpty(paramNames)) {
            return StringPool.EMPTY;
        }
        Expression expression = parser.parseExpression(spELString);
        EvaluationContext context = new StandardEvaluationContext();
        Object[] args = joinPoint.getArgs();
        for(int i = 0 ; i < args.length && i < paramNames.length ; i++) {
            if (Fc.isNotBlank(paramNames[i])) {
                context.setVariable(paramNames[i], args[i]);
            }
        }
        Object value = expression.getValue(context);
        return Fc.isNull(value) ? StringPool.EMPTY : value.toString();
    }

    private OperateInfo copyOperateLog(com.itxinfei.callcenter.platform.exception.annotation.OperateLog operateLog){
        return new OperateInfo()
                .title(operateLog.title())
                .businessType(operateLog.businessType())
                .businessOther(operateLog.businessOther())
                .isSaveLog(operateLog.isSaveLog())
                .isSaveRequestData(operateLog.isSaveRequestData())
                .content(operateLog.content())
                .recordId(operateLog.recordId());
    }
}

