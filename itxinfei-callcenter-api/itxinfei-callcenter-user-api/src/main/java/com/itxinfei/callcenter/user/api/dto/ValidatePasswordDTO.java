package com.itxinfei.callcenter.user.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 账号密码
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class ValidatePasswordDTO implements Serializable {

    /**
     * 账号
     **/
    private String account;
    /**
     * 密码
     **/
    private String password;
    /**
     * 租户编码
     **/
    private String tenantCode;

}
