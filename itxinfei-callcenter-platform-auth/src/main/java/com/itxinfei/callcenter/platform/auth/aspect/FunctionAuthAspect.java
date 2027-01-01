package com.itxinfei.callcenter.platform.auth.aspect;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotationUtils;
import com.itxinfei.callcenter.platform.auth.annotation.Function;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;

import java.lang.reflect.Method;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * 权限切入点
 *
 * @author itxinfei（心飞为你飞）
 * @date 2022/10/6 16:53
 */
@Slf4j
@Aspect
@Configuration
@RequiredArgsConstructor
public class FunctionAuthAspect {

    private final CallcenterProperties callcenterProperties;
    private final AuthProperties authProperties;

    /**
     * 配置织入点
     * @author itxinfei（心飞为你飞）
     **/
    @Pointcut("@annotation(com.itxinfei.callcenter.platform.auth.annotation.Function)")
    public void authPointCut(){ }

    /**
     * 处理前执行
     * @param joinPoint 切点
     */
    @SneakyThrows(GeneralSecurityException.class)
    @Before("authPointCut()")
    public void doBefore(JoinPoint joinPoint){

        // 不再由 env=dev 单独豁免（误设生产环境变量即全量放行按钮权限）；
        // 仅当显式打开 function-dev-bypass 时才跳过，便于本地联调
        if (Fc.equalsValue(callcenterProperties.getEnv(), CallcenterConstants.DEV_CODE)
                && Boolean.TRUE.equals(authProperties.getFunctionDevBypass())) {
            return;
        }

        // 是否启用@function注解拦截
        if (!authProperties.getEnableFunction()){
            return;
        }

        Function function = getAnnotation(joinPoint);
        if (Fc.isNull(function)){
            return;
        }

        HttpServletRequest request = WebUtil.getRequest();
        if (Fc.isNull(request)){
            return;
        }

        String menuCode = request.getHeader(CallcenterConstants.HEADER_MENU);
        if (Fc.isBlank(menuCode)){
            log.warn("请求中没有带{}头，判定为非法访问！！！", CallcenterConstants.HEADER_MENU);
            throw new GeneralSecurityException("非法访问！！！");
        }

        // 客户端身份取自登录令牌，取不到时（服务间调用）退回请求头
        boolean is = Arrays.stream(function.menus()).filter(menu -> Fc.equalsValue(menu.client(), resolveClientCode())).anyMatch(menu -> Fc.equalsValue(menuCode,menu.menuCode()));
        if (!is){
            log.warn("请求头{}值不匹配，判定为非法访问！！！", CallcenterConstants.HEADER_MENU);
            throw new GeneralSecurityException("非法访问！！！");
        }

    }

    /**
     * 客户端身份解析：登录令牌优先，服务间调用（无令牌）退回请求头。
     */
    private String resolveClientCode() {
        String clientCode = ShieldUtil.getClientCodeFromToken();
        return Fc.isBlank(clientCode) ? ShieldUtil.getClientCodeFromHeader() : clientCode;
    }

    /**
     * 是否存在注解，如果存在就获取
     */
    private Function getAnnotation(JoinPoint joinPoint) {
        Signature signature = joinPoint.getSignature();
        MethodSignature methodSignature = (MethodSignature) signature;
        Method method = methodSignature.getMethod();

        if (Fc.notNull(method)) {
            return AnnotationUtils.getAnnotation(method,Function.class);
        }
        return null;
    }

}
