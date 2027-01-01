package com.itxinfei.callcenter.platform.argument;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.net.url.UrlQuery;
import com.alibaba.fastjson2.JSONObject;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.lang.Nullable;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.accept.ContentNegotiationManager;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor;
import com.itxinfei.callcenter.platform.constants.CharsetKit;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.JsonUtil;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * RequestSingleBody参数解析器
 *  解决获取body（JSON）下指定名称的参数值
 *
 * @author itxinfei（心飞为你飞）
 */
public class RequestBodyHandlerMethodArgumentResolver extends RequestResponseBodyMethodProcessor {

    private static final ThreadLocal<Object> BODY = new ThreadLocal<>();
    private static final ThreadLocal<Long> BODY_PARAM_COUNT = new ThreadLocal<>();

    /**
     * Basic constructor with converters only. Suitable for resolving
     * {@code @RequestBody}. For handling {@code @ResponseBody} consider also
     * providing a {@code ContentNegotiationManager}.
     */
    public RequestBodyHandlerMethodArgumentResolver(List<HttpMessageConverter<?>> converters) {
        super(converters);
    }

    /**
     * Basic constructor with converters and {@code ContentNegotiationManager}.
     * Suitable for resolving {@code @RequestBody} and handling
     * {@code @ResponseBody} without {@code Request~} or
     * {@code ResponseBodyAdvice}.
     */
    public RequestBodyHandlerMethodArgumentResolver(List<HttpMessageConverter<?>> converters,
                                              @Nullable ContentNegotiationManager manager) {

        super(converters, manager);
    }

    /**
     * Complete constructor for resolving {@code @RequestBody} method arguments.
     * For handling {@code @ResponseBody} consider also providing a
     * {@code ContentNegotiationManager}.
     * @since 4.2
     */
    public RequestBodyHandlerMethodArgumentResolver(List<HttpMessageConverter<?>> converters,
                                              @Nullable List<Object> requestResponseBodyAdvice) {

        super(converters, null, requestResponseBodyAdvice);
    }

    /**
     * Complete constructor for resolving {@code @RequestBody} and handling
     * {@code @ResponseBody}.
     */
    public RequestBodyHandlerMethodArgumentResolver(List<HttpMessageConverter<?>> converters,
                                              @Nullable ContentNegotiationManager manager, @Nullable List<Object> requestResponseBodyAdvice) {

        super(converters, manager, requestResponseBodyAdvice);
    }


    /**
     * Whether the given {@linkplain MethodParameter method parameter} is
     * supported by this resolver.
     *
     * @param parameter the method parameter to check
     * @return {@code true} if this resolver supports the supplied parameter;
     * {@code false} otherwise
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        RequestSingleBody singleBody = parameter.getParameterAnnotation(RequestSingleBody.class);
        return parameter.hasParameterAnnotation(RequestSingleBody.class) && Fc.notNull(singleBody);
    }

    /**
     * Resolves a method parameter into an argument value from a given request.
     * A {@link ModelAndViewContainer} provides access to the model for the
     * request. A {@link WebDataBinderFactory} provides a way to create
     * a {@link WebDataBinder} instance when needed for data binding and
     * type conversion purposes.
     *
     * @param parameter     the method parameter to resolve. This parameter must
     *                      have previously been passed to {@link #supportsParameter} which must
     *                      have returned {@code true}.
     * @param mavContainer  the ModelAndViewContainer for the current request
     * @param webRequest    the current request
     * @param binderFactory a factory for creating {@link WebDataBinder} instances
     * @return the resolved argument value, or {@code null} if not resolvable
     * @throws Exception in case of errors with the preparation of argument values
     */
    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer, NativeWebRequest webRequest, WebDataBinderFactory binderFactory) throws Exception {
        RequestSingleBody singleBody = parameter.getParameterAnnotation(RequestSingleBody.class);
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (Fc.isNull(request)){
            return null;
        }

        // 存储遍历次数
        BODY_PARAM_COUNT.set(Fc.toLong(BODY_PARAM_COUNT.get(), 0)+1);

        String name = (singleBody != null && StringUtils.hasLength(singleBody.name()) ?
                singleBody.name() : parameter.getParameterName());
        Assert.state(name != null, "Unresolvable parameter name");

        Object arg = BODY.get();
        if (Fc.isNull(arg)){
            arg = readWithMessageConverters(webRequest, parameter, String.class);
            BODY.set(arg);
        }

        long count = Arrays.stream(Objects.requireNonNull(parameter.getMethod()).getParameters()).filter(p->p.isAnnotationPresent(RequestSingleBody.class)).count();
        // 如果是最后一次，就去清空
        if (Fc.equalsValue(count, BODY_PARAM_COUNT.get())){
            // 请求体只在多次 @RequestSingleBody 之间复用：按参数个数判断最后一次读取后清理
            // ThreadLocal；项目未接 request 销毁回调，先用计数兜底。
            BODY.remove();
            BODY_PARAM_COUNT.remove();
        }


        if (Fc.notNull(arg)){
            String body = Fc.toStr(arg);
            if (JsonUtil.isJsonObject(body)){
                JSONObject jsonObject = JSONObject.parseObject(body);
                if (!jsonObject.containsKey(name) && checkRequired(parameter)) {
                    throw new HttpMessageNotReadableException("Required request body["+name+"] is missing: " +
                            parameter.getExecutable().toGenericString(), new ServletServerHttpRequest(request));
                }
                Object value = jsonObject.getObject(name, parameter.getNestedGenericParameterType());
                return Fc.isNull(value) ? defaultValueOr(singleBody, parameter) : value;
            } else {
                 UrlQuery query = UrlQuery.of(body, CharsetKit.CHARSET_UTF_8);
                if (!query.getQueryMap().containsKey(name) && checkRequired(parameter)) {
                    throw new HttpMessageNotReadableException("Required request body["+name+"] is missing: " +
                            parameter.getExecutable().toGenericString(), new ServletServerHttpRequest(request));
                }
                Object value = Convert.convert(parameter.getNestedGenericParameterType(), query.get(name));
                return Fc.isNull(value) ? defaultValueOr(singleBody, parameter) : value;
            }
        }
        // 请求体整体缺失：非必填且有默认值时回落（O-T8-02），否则维持原行为返回 null
        return defaultValueOr(singleBody, parameter);
    }

    /**
     * 参数未传或非必填时的缺省值回落：{@code @RequestSingleBody(defaultValue=...)} 声明了缺省值，
     * 且未显式要求必填时，用缺省值代替 null（Spring 注解约定：给了 defaultValue 即隐含非必填）。
     */
    private Object defaultValueOr(RequestSingleBody singleBody, MethodParameter parameter) {
        if (singleBody == null || singleBody.required() || !StringUtils.hasLength(singleBody.defaultValue())) {
            return null;
        }
        return Convert.convert(parameter.getNestedGenericParameterType(), singleBody.defaultValue());
    }

    @Override
    protected boolean checkRequired(MethodParameter parameter) {
        RequestSingleBody requestSingleBody = parameter.getParameterAnnotation(RequestSingleBody.class);
        if (requestSingleBody == null) {
            return false;
        }
        // 给了 defaultValue 即隐含非必填，避免「不传就用默认值」的接口反而报缺参
        if (StringUtils.hasLength(requestSingleBody.defaultValue())) {
            return false;
        }
        return requestSingleBody.required() && !parameter.isOptional();
    }


}
