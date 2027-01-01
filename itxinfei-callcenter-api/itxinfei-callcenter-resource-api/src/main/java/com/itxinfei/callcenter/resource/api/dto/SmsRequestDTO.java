package com.itxinfei.callcenter.resource.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 短信请求参数
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class SmsRequestDTO implements Serializable {

    /**
     * 编码
     **/
    private String code;
    /**
     * 参数
     **/
    private Map<String,String> map;
    /**
     * 手机号码
     **/
    private List<String> phones;

}
