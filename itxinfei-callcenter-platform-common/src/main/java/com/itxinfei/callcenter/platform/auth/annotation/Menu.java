package com.itxinfei.callcenter.platform.auth.annotation;

import java.lang.annotation.*;

/**
 * 菜单/功能节点声明注解，供 FunctionGenerate 扫描生成权限节点。
 * <p>
 * 由 jpower {@code com.itxinfei.callcenter.platform.auth.annotation.Menu} 内化而来，语义完全一致。
 *
 * @author itxinfei
 * @date 2022-09-30 16:40
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Menu {

    /**
     * 按钮或接口名称
     * e.g: 如果这个值为空，则取@Function注解的value值
     **/
    String name() default "";
    /**
     * 客户端编号
     **/
    String client();
    /**
     * 菜单编号
     **/
    String menuCode();

    /**
     * 按钮编号，如果为空则说明在菜单下面
     **/
    String btnCode() default "";

    /**
     * 功能编号
     **/
    String code();

    /**
     * 功能类型
     **/
    TYPE type();

    enum TYPE
    {
        /**
         * 按钮
         */
        BTN,

        /**
         * 接口
         */
        INTERFACE
    }

}
