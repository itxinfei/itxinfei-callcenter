package com.itxinfei.callcenter.platform.exception.model;

import lombok.Data;

import java.io.Serializable;

/**
 * 登录日志对象：记录「谁在什么时候从哪个 IP 尝试登录、成没成」。
 *
 * <p>字段口径见 docs/74 §4.2：{@code user_code}（账号）、{@code login_time}、{@code ip}、{@code result}。
 * 这里用 {@code loginIp} 而不是复用父类的 {@code operIp}——登录 IP 是安全审计字段，
 * 语义上不该和操作日志的操作 IP 混用同一个名字。</p>
 *
 * @author itxinfei（心飞为你飞）
 **/
@Data
public class LoginLogDTO extends LogDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 登录账号（loginId，手机号登录时为手机号） */
    private String userCode;

    /** 用户姓名，失败时可能取不到 */
    private String userName;

    /** 授权类型：password/captcha/phone/otherCode/refresh_token */
    private String grantType;

    /** 登录时间 */
    private String loginTime;

    /** 登录 IP */
    private String loginIp;

    /** 结果：0成功 1失败 */
    private Integer result;

    /** 失败原因，成功时为空 */
    private String failReason;

    /** 是否成功 */
    public boolean isSuccess() {
        return result != null && result == 0;
    }
}
