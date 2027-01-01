package com.itxinfei.callcenter.aster.pojo.dto.line;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 线路测试请求。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "线路测试请求")
public class LineProviderTestDTO {

    @Schema(description = "供应商标识；为空时使用当前激活供应商", example = "mock")
    private String provider;

    @Schema(description = "中继ID，SIP 中继测试时必填", example = "1")
    private Long trunkId;

    @Pattern(regexp = "^$|^[0-9*#+]{2,32}$", message = "测试被叫号码只允许数字、*、#、+")
    @Schema(description = "测试被叫号码", example = "13800138000")
    private String phone;

    @Pattern(regexp = "^$|^[0-9*#+]{2,32}$", message = "测试 DID 只允许数字、*、#、+")
    @Schema(description = "测试 DID", example = "400000000")
    private String did;

    @Pattern(regexp = "^(connectivity|inbound|outbound)$", message = "测试类型只支持 connectivity、inbound、outbound")
    @Schema(description = "测试类型", example = "connectivity")
    private String mode = "connectivity";

    @Schema(description = "是否只做干跑；默认 true", example = "true")
    private Boolean dryRun = Boolean.TRUE;
}
