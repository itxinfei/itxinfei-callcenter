package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 线路测试命令。
 * <p>
 * dryRun=true 时只允许适配器做配置校验或干跑，不得发起真实外呼、不得写运营商数据。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路测试命令")
public class LineProviderTestCommand {

    @Schema(description = "供应商标识；为空时使用当前激活供应商")
    private String provider;

    @Schema(description = "当前租户编码")
    private String tenantCode;

    @Schema(description = "中继ID，SIP 中继测试时必填")
    private Long trunkId;

    @Schema(description = "测试被叫号码")
    private String phone;

    @Schema(description = "测试 DID")
    private String did;

    @Schema(description = "测试类型 connectivity/inbound/outbound")
    @Builder.Default
    private String mode = "connectivity";

    @Schema(description = "是否只做干跑")
    @Builder.Default
    private Boolean dryRun = Boolean.TRUE;
}
