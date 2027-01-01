package com.itxinfei.callcenter.maxkb.config.annotation;

import com.github.lianjiatech.retrofit.spring.boot.interceptor.BasePathMatchInterceptor;
import com.github.lianjiatech.retrofit.spring.boot.interceptor.InterceptMark;
import com.itxinfei.callcenter.maxkb.config.MaxKBTokenInterceptor;

import java.lang.annotation.*;

/**
 * @author itxinfei（心飞为你飞）
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@InterceptMark
public @interface Token {

    String[] include() default {"/**"};

    String[] exclude() default {};

    Class<? extends BasePathMatchInterceptor> handler() default MaxKBTokenInterceptor.class;

}
