package com.itxinfei.callcenter.platform.dbs.config.annotation;

import java.lang.annotation.*;

/**
 * @author itxinfei（心飞为你飞）
 */
@Target({ ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface NoSqlLog {

}
