package com.itxinfei.callcenter.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.auth.utils.TokenUtil;

import java.io.Serial;
import java.io.Serializable;

/**
 * 登录参数
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "登录信息")
public class TokenParameter implements Serializable {

    @Serial
	private static final long serialVersionUID = -4699837505759904032L;

    @Schema(description = "租户编码")
    private String tenantCode;
    @Schema(description = "账号")
    private String loginId;
    @Schema(description = "密码")
    private String passWord;
    @Schema(description = "授权类型 (密码登录=password、验证码登录=captcha、第三方平台登录=otherCode、手机号验证码登录=phone、刷新token=refresh_token)")
    private String grantType;
    @Schema(description = "刷新token   token过期时用刷新token获取新token时必填")
    private String refreshToken;
    @Schema(description = "手机号   grantType=phone时必填")
    private String phone;
    @Schema(description = "手机号验证码   grantType=phone时必填")
    private String phoneCode;
    @Schema(description = "第三方平台标识  grantType=otherCode时必填")
    private String otherCode;
    @Schema(description = "用户类型   具体值由后端提供",name = TokenUtil.USER_TYPE_HEADER_KEY)
    private String userType;
    @Schema(description = "验证码key  grantType=captcha时必填")
    private String captchaKey;
    @Schema(description = "验证码key  grantType=captcha时必填")
    private String captchaCode;
}
