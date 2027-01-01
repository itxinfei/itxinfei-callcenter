package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 供应商号码预留/释放命令。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "供应商号码预留/释放命令")
public class LineNumberCommand {

    @Schema(description = "供应商标识；为空时使用当前激活供应商")
    private String provider;

    @Schema(description = "当前租户编码")
    private String tenantCode;

    @Schema(description = "号码；预留时可为空，由供应商分配")
    private String number;

    @Schema(description = "供应商侧引用ID；释放时可用")
    private String providerRef;

    @Schema(description = "归属地")
    private String region;

    @Schema(description = "号码类型 DID/FIXED/MOBILE")
    private String numberType;

    @Schema(description = "是否只做干跑；真实预留必须显式传 false")
    @Builder.Default
    private Boolean dryRun = Boolean.TRUE;
}
