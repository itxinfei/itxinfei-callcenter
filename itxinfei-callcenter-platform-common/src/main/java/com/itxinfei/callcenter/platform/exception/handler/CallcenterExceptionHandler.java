package com.itxinfei.callcenter.platform.exception.handler;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.listener.ErrorLogEvent;
import com.itxinfei.callcenter.platform.exception.model.ErrorLogDTO;
import com.itxinfei.callcenter.platform.exception.throwable.BusinessException;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.exception.utils.FieldCompletionUtil;
import com.itxinfei.callcenter.platform.exception.vo.ErrorReturnJson;
import com.itxinfei.callcenter.platform.log.trace.TraceIdPatternConverter;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.user.UserConfig;
import com.itxinfei.callcenter.platform.util.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.io.IOException;

/**
 * 全局异常获取
 *
 * @author itxinfei（心飞为你飞）
 **/
@Slf4j
@RestControllerAdvice
public class CallcenterExceptionHandler {

    @Autowired(required = false)
    private UserConfig userConfig;

    /**
     * Tomcat 客户端断连异常类名，用字符串判断避免强依赖 Tomcat（Boot 4 已移除 Undertow，容器为 Tomcat）
     */
    private static final String CLIENT_ABORT_EXCEPTION = "org.apache.catalina.connector.ClientAbortException";

    /**
     * 系统异常对外统一文案：原始异常消息可能含 SQL 片段、表结构或内部类路径，只进日志与错误表。
     */
    private static final String SYSTEM_ERROR_MESSAGE = "系统繁忙，请稍后重试";

    /**
     * 客户端主动断开连接（Broken pipe）时可能出现的异常消息关键字，兼容中英文及不同 JDK/容器环境
     */
    private static final String[] CLIENT_ABORT_KEYWORDS = {
            "Broken pipe",
            "Connection reset",
            "aborted by the software in your host machine",
            "你的主机中的软件中止了一个已建立的连接",
            "远程主机强迫关闭了一个现有的连接"
    };

    /**
     * 根包名延迟获取：本类会被 BeanDefinitionRegistryPostProcessor（如 retrofit 的 PathMatchInterceptorBdfProcessor）
     * 在容器 refresh 早期 Class.forName 触发 clinit，那时 SpringUtil 尚未拿到 SpringApplication；
     * 放到独立 Holder 中首次调用才初始化，避开时机依赖。
     */
    private static String rootPackage() {
        return RootPackageHolder.PACKAGE;
    }

    /** 主类推断失败时的兜底根包：包名统一后的项目基础包 */
    private static final String DEFAULT_ROOT_PACKAGE = "com.itxinfei.callcenter";

    private static final class RootPackageHolder {
        private static final String PACKAGE = resolveRootPackage();

        /**
         * SpringUtil 可能尚未拿到 SpringApplication（容器 refresh 早期），或 fat jar 下
         * getMainApplicationClass() 推断为 null；任一情况都不能让 Holder 初始化失败，
         * 否则异常处理器整体 NoClassDefFoundError，业务报错全部被吞成 500。
         */
        private static String resolveRootPackage() {
            try {
                Class<?> mainClass = SpringUtil.getMainClass();
                if (mainClass != null) {
                    String pkg = ClassUtil.getPackage(mainClass);
                    if (StrUtil.isNotBlank(pkg)) {
                        return pkg;
                    }
                }
            } catch (Throwable ignore) {
                // 落到兜底包名
            }
            return DEFAULT_ROOT_PACKAGE;
        }
    }

    /**
     * 404 NOT_FOUND
     * @param e
     * @return
     */
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ErrorReturnJson handlerNotFoundException(Exception e) {
        String currentPath = WebUtil.getRequest().getServletPath();
        ErrorReturnJson r = new ErrorReturnJson();
        r.setMessage(e.getMessage());
        if(StringPool.SLASH.equals(currentPath)){
            r.setCode(HttpStatus.OK.value());
            r.setStatus(true);
            r.setMessage(HttpStatus.OK.name());
            return r;
        }
        r.setCode(HttpStatus.NOT_FOUND.value());
        r.setStatus(false);
        return r;
    }

    /**
     * 请求体/表单对象绑定校验失败（@RequestBody、@ModelAttribute 上的 @Valid/@Validated 触发）
     */
    @ExceptionHandler(value = {MethodArgumentNotValidException.class, BindException.class})
    public ErrorReturnJson methodArgumentNotValidHandler(BindException e){
        FieldError fieldError = e.getBindingResult().getFieldError();
        String message = Fc.notNull(fieldError) ? fieldError.getDefaultMessage() : e.getMessage();
        return buildArgError(message);
    }

    /**
     * 方法级参数校验异常处理。
     * <p>
     * 控制器类标注 {@code @Validated} 时，方法参数上的约束注解（@NotBlank 等）由 AOP
     * {@code MethodValidationInterceptor} 校验并抛出 {@link ConstraintViolationException}。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ErrorReturnJson constraintViolationHandler(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .filter(Fc::isNotBlank)
                .findFirst()
                .orElse(e.getMessage());
        return buildArgError(message);
    }

    /**
     * Spring 6.1+ 控制器内建方法校验异常处理。
     * <p>
     * 当控制器未使用类级 {@code @Validated}，而方法参数上直接标注约束注解时，
     * 由 Spring MVC 内建方法校验抛出 {@link HandlerMethodValidationException}。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ErrorReturnJson handlerMethodValidationHandler(HandlerMethodValidationException e) {
        String message = e.getAllErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(Fc::isNotBlank)
                .findFirst()
                .orElse(e.getMessage());
        return buildArgError(message);
    }

    /**
     * 客户端请求本身不合法：参数/请求头/Cookie 缺失或不满足、类型不匹配、请求体无法解析、
     * 请求方法不支持、媒体类型不支持、multipart 缺 part。
     * <p>
     * 这些都由客户端使用方式导致，统一按「参数错误」码返回（{@link CallcenterError#Arg}）；否则会落到兜底
     * Exception 分支变成系统码 500 + 「系统繁忙」，让前端与集成方既看不出真因、也拿不到可自助修正的提示
     * （D-T21-01 首修，O-T22-02 补齐方法与媒体类型）。{@code ServletRequestBindingException}
     * 作为父类一次覆盖 {@code MissingServletRequestParameter}/{@code MissingPathVariable}/
     * {@code MissingRequestHeader}/{@code MissingRequestCookie}/{@code UnsatisfiedServletRequestParameter} 等子类。
     */
    @ExceptionHandler(value = {ServletRequestBindingException.class,
            HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class,
            HttpMediaTypeNotAcceptableException.class, MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ErrorReturnJson requestBindHandler(Exception e) {
        return buildArgError(e.getMessage());
    }

    /**
     * 构建统一的参数校验错误响应
     *
     * @param message 校验错误提示信息
     * @return 参数错误响应体
     */
    private ErrorReturnJson buildArgError(String message) {
        ErrorReturnJson r = new ErrorReturnJson();
        r.setMessage(message);
        r.setCode(CallcenterError.Arg.getCode());
        r.setStatus(false);
        return r;
    }

    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public void handleException(AsyncRequestTimeoutException e) {
        log.error("CControlAdvice.handleException ex={}", e.getMessage());
        ErrorReturnJson r = new ErrorReturnJson();
        r.setCode(500);
        r.setStatus(false);
        r.setMessage(e.getLocalizedMessage());
    }

	@ExceptionHandler(CallcenterException.class)
	public ErrorReturnJson callcenterException(HttpServletResponse response, CallcenterException e) {
		ErrorReturnJson r = new ErrorReturnJson();
		r.setMessage(ExceptionUtil.unwrap(e).getMessage());
		r.setCode(e.getCode());
		r.setStatus(false);
		if (e.getCode() == HttpStatus.PROXY_AUTHENTICATION_REQUIRED.value() || e.getCode() == HttpStatus.UNAUTHORIZED.value()) {
			response.setStatus(HttpStatus.UNAUTHORIZED.value());
		}
		return r;
	}

    /**
     * 系统异常处理，比如：404,500
     * @param request
     * @param e
     * @return
     * @throws Exception
     */
    @ExceptionHandler(value = Exception.class)
    public ErrorReturnJson defaultErrorHandler(HttpServletRequest request, HttpServletResponse response, Exception e){

        if (isClientAbort(e)) {
            log.warn("客户端中断连接,url===>>{},msg===>>{}", request.getRequestURI(), e.getMessage());
            return null;
        }

        // 生成 traceId：随响应返回给调用方，同时写入 MDC，使本次请求的日志行可直接被检索（O-T22-01）
        String traceId = Fc.randomUUID();
        MDC.put(TraceIdPatternConverter.TRACE_ID, traceId);
        try {
            ErrorReturnJson r = new ErrorReturnJson();
            r.setTraceId(traceId);
            if (e instanceof BusinessException) {
                // 业务异常的 message 本身就是给用户看的提示，保留原文
                r.setMessage(ExceptionUtil.unwrap(e).getMessage());
                r.setCode(HttpStatus.NOT_IMPLEMENTED.value());
            } else {
                // 非业务异常一律不回显原始消息（可能带 SQL/表结构），完整堆栈只进日志与错误表
                r.setMessage(SYSTEM_ERROR_MESSAGE);
                r.setCode(HttpStatus.INTERNAL_SERVER_ERROR.value());
                createLog(request, e);
                log.error("运行异常,traceId={},异常信息===>>{}{}", traceId, StringPool.NEWLINE, ExceptionUtil.getStackTraceAsString(e));
            }
            r.setStatus(false);
            return r;
        } finally {
            // 线程会归还容器复用，必须清理，避免下一个请求的日志串用本次 traceId
            MDC.remove(TraceIdPatternConverter.TRACE_ID);
        }
    }

    /**
     * 错误事件发布
     * @author itxinfei（心飞为你飞）
     * @return void
     */
    private void createLog(HttpServletRequest request, Exception e) {
        ErrorLogDTO errorLog = new ErrorLogDTO();

        FieldCompletionUtil.requestInfo(errorLog, request);
        if (Fc.notNull(userConfig)){
            FieldCompletionUtil.userInfo(errorLog, userConfig.queryUser());
        }

        StackTraceElement element = getStackTrace(e.getStackTrace());

        errorLog.setMessage(e.getMessage());
        errorLog.setMethodClass(element.getClassName());
        errorLog.setMethodName(element.getMethodName());
        errorLog.setLineNumber(element.getLineNumber());
        errorLog.setError(ExceptionUtil.getStackTraceAsString(e));
        errorLog.setExceptionName(e.getClass().getName());
        SpringUtil.publishEvent(new ErrorLogEvent(errorLog));
    }

    /**
     * 判断是否为客户端主动断开连接导致的异常（Broken pipe / Connection reset）。
     * <p>
     * 此类异常发生在服务端向 socket 写响应体时对端已关闭连接，属于正常网络现象，
     * 不应作为系统错误记录日志与发布错误事件。沿 cause 链采用类型/类名/关键字三重判定，
     * 兼容 Undertow、Tomcat 及中英文 JDK 环境。
     *
     * @param e 待判断的异常
     * @return true 表示客户端断连异常
     */
    private boolean isClientAbort(Throwable e) {
        Throwable cause = e;
        while (Fc.notNull(cause)) {
            if (CLIENT_ABORT_EXCEPTION.equals(cause.getClass().getName())) {
                return true;
            }
            if (cause instanceof IOException && StrUtil.isNotBlank(cause.getMessage())) {
                for (String keyword : CLIENT_ABORT_KEYWORDS) {
                    if (StrUtil.containsIgnoreCase(cause.getMessage(), keyword)) {
                        return true;
                    }
                }
            }
            // 防止异常自引用导致死循环
            cause = cause.getCause() == cause ? null : cause.getCause();
        }
        return false;
    }

    private StackTraceElement getStackTrace(StackTraceElement[] elements){
        for (StackTraceElement element : elements) {
            if (StrUtil.startWith(element.getClassName(), rootPackage())){
                return element;
            }
        }
        return elements[0];
    }

}

