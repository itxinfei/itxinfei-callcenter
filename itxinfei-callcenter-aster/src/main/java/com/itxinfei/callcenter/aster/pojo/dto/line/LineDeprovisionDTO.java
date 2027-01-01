package com.itxinfei.callcenter.aster.pojo.dto.line;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 线路回收请求。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "线路回收请求")
public class LineDeprovisionDTO {

    @Schema(description = "供应商标识；为空时使用当前激活供应商", example = "mock")
    private String provider;

    @Schema(description = "本地中继ID", example = "1")
    private Long trunkId;

    @Size(max = 128, message = "供应商引用ID不能超过 128 个字符")
    @Schema(description = "供应商侧引用ID")
    private String providerRef;

    @Schema(description = "是否只做干跑；默认 true", example = "true")
    private Boolean dryRun = Boolean.TRUE;
}
