package com.itxinfei.callcenter.resource.api.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * 短信验证参数
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Accessors(chain = true)
public class SmsValidateDTO implements Serializable {

    /**
     * 编码
     **/
    private String code;
    /**
     * 手机号
     **/
    private String phone;

}
