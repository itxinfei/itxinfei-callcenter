package com.itxinfei.callcenter.aster.pojo.vo.platform;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 平台租户操作审计。
 */
@Data
public class PlatformAuditVO {

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "操作人ID")
    private Long operatorId;

    @Schema(description = "操作人登录名")
    private String operatorLogin;

    @Schema(description = "操作人来源租户")
    private String sourceTenant;

    @Schema(description = "目标租户")
    private String targetTenant;

    @Schema(description = "操作类型")
    private String action;

    @Schema(description = "操作原因")
    private String reason;

    @Schema(description = "补充说明")
    private String detail;

    @Schema(description = "作用域令牌指纹")
    private String tokenFingerprint;

    @Schema(description = "作用域令牌过期时间")
    private Date expireTime;

    @Schema(description = "操作时间")
    private Date createTime;
}
