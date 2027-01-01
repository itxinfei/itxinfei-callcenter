package com.itxinfei.callcenter.aster.pojo.dto.line;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 供应商号码释放请求。号码和供应商引用ID至少传一个。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "供应商号码释放请求")
public class LineNumberReleaseDTO {

    @Schema(description = "供应商标识；为空时使用当前激活供应商", example = "mock")
    private String provider;

    @Pattern(regexp = "^$|^[0-9+*#]{2,32}$", message = "号码只允许数字、+、*、#")
    @Schema(description = "号码", example = "400000001")
    private String number;

    @Size(max = 128, message = "供应商引用ID不能超过 128 个字符")
    @Schema(description = "供应商侧引用ID")
    private String providerRef;

    @Schema(description = "是否只做干跑；默认 true", example = "true")
    private Boolean dryRun = Boolean.TRUE;
}
