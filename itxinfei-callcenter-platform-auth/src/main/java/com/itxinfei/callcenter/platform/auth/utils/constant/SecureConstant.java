package com.itxinfei.callcenter.platform.auth.utils.constant;

import com.itxinfei.callcenter.platform.constants.CallcenterConstants;

/**
 * 授权校验常量
 *
 * @author itxinfei（心飞为你飞）
 **/
public interface SecureConstant {

    /**
     * 认证请求头
     */
    String BASIC_HEADER_KEY = CallcenterConstants.CLIENT_HEADER;

    /**
     * 认证请求头前缀
     */
    String BASIC_HEADER_PREFIX = "Basic ";

    /**
     * 认证请求头前缀
     */
    String BASIC_HEADER_PREFIX_EXT = "Basic%20";


}
