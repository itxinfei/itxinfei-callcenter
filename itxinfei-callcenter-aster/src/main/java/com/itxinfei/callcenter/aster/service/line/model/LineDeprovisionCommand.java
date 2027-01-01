package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 线路回收命令。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路回收命令")
public class LineDeprovisionCommand {

    @Schema(description = "供应商标识；为空时使用当前激活供应商")
    private String provider;

    @Schema(description = "当前租户编码")
    private String tenantCode;

    @Schema(description = "本地中继ID")
    private Long trunkId;

    @Schema(description = "供应商侧引用ID")
    private String providerRef;

    @Schema(description = "是否只做干跑；真实回收必须显式传 false")
    @Builder.Default
    private Boolean dryRun = Boolean.TRUE;
}
