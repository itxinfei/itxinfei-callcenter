package com.itxinfei.callcenter.platform.constants;


import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 系统常量
 *
 * @author itxinfei（心飞为你飞）
 **/
public class CallcenterConstants {

    /**
     * 开发环境
     */
    public static final String DEV_CODE = "dev";

    /**
     * 生产环境
     */
    public static final String PROD_CODE = "prod";

    /**
     * 测试环境
     */
    public static final String TEST_CODE = "test";

    /** 顶级节点CODE **/
	public static final String TOP_CODE = "-1";
	public static final Long TOP_CODE_LONG = Fc.toLong(TOP_CODE);

    /** 默认国家编码 **/
    public static final String COUNTRY_CODE = "CHN";

    /** 框架版本 **/
    public static final String ITXINFEI_CALLCENTER_VERSION = "3.0.7";

    /**
     * 测试环境验证码
     **/
    public static final String CODE_TEST = "0000";

    /**
     * 默认验证码短信得编码
     **/
    public static final String VALIDATE_SMS_CODE = "validate";

    public static final String ITXINFEI_CALLCENTER = "itxinfei-callcenter";
    /** 国际化语言HEADER **/
    public static final String I18N_KEY = "Accept-Language";
    /** token请求头 **/
    public static final String AUTH_HEADER = "Authorization";
    /** 客户端识别码请求头（登录时携带 Basic base64(clientCode:clientSecret)） **/
    public static final String CLIENT_HEADER = "itxinfei-callcenter-auth";
    /** 租户编码请求头 **/
    public static final String HEADER_TENANT = "Tenant-Code";
    /** 菜单编码请求头 **/
    public static final String HEADER_MENU = "Menu-Code";

}
