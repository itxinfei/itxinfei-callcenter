package com.itxinfei.callcenter.log.dbs.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;

/**
 * 登录日志：谁在什么时候从哪个 IP 尝试登录、成没成（docs/74 §4.2）。
 *
 * <p>不继承 {@link LogBase}：那张表是给操作日志用的，url/method/param 等列对登录没有意义，
 * 继承过来会带一堆恒为 null 的字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "tb_log_login")
@EqualsAndHashCode(callSuper = true)
public class LogLogin extends BaseEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "服务名称")
    private String serverName;

    @Schema(description = "服务器ip")
    private String serverIp;

    @Schema(description = "服务器名")
    private String serverHost;

    @Schema(description = "环境")
    private String env;

    @Schema(description = "登录客户端")
    private String clientCode;

    @Schema(description = "授权类型 password/captcha/phone/otherCode/refresh_token")
    private String grantType;

    @Schema(description = "登录账号（loginId，手机号登录时为手机号）")
    private String userCode;

    @Schema(description = "用户姓名")
    private String userName;

    /**
     * 用字符串而非 LocalDateTime：登录事件由 auth 服务经 Feign 传过来，
     * 时间字段统一成 {@code yyyy-MM-dd HH:mm:ss} 可以避免各服务 Jackson 时间序列化策略不一致导致的解析失败。
     */
    @Schema(description = "登录时间 yyyy-MM-dd HH:mm:ss")
    private String loginTime;

    @Schema(description = "登录IP")
    private String loginIp;

    @Schema(description = "结果 0成功 1失败")
    private Integer result;

    @Schema(description = "失败原因")
    private String failReason;

}
