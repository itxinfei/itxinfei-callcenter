package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 线路开通命令。真实运营商开通通常需要异步任务，这里先保留同步契约和幂等键位置。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路开通命令")
public class LineProvisionCommand {

    @Schema(description = "供应商标识；为空时使用当前激活供应商")
    private String provider;

    @Schema(description = "当前租户编码")
    private String tenantCode;

    @Schema(description = "本地中继ID")
    private Long trunkId;

    @Schema(description = "本地中继名称")
    private String trunkName;

    @Schema(description = "线路号码/主叫号码")
    private String lineNumber;

    @Schema(description = "对接方式 IP/AUTH")
    private String connectType;

    @Schema(description = "对端地址")
    private String host;

    @Schema(description = "对端端口")
    private Integer port;

    @Schema(description = "认证账号")
    private String authUsername;

    @Schema(description = "认证密码，只写不读")
    private String authPassword;

    @Schema(description = "供应商私有参数，后续按供应商契约解释")
    @Builder.Default
    private Map<String, Object> attributes = new LinkedHashMap<>();

    @Schema(description = "是否只做干跑；真实开通必须显式传 false")
    @Builder.Default
    private Boolean dryRun = Boolean.TRUE;
}
