package com.itxinfei.callcenter.aster.pojo.dto.line;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 供应商号码预留请求。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "供应商号码预留请求")
public class LineNumberReserveDTO {

    @Schema(description = "供应商标识；为空时使用当前激活供应商", example = "mock")
    private String provider;

    @Pattern(regexp = "^$|^[0-9+*#]{2,32}$", message = "号码只允许数字、+、*、#")
    @Schema(description = "指定号码；为空时由供应商分配", example = "400000001")
    private String number;

    @Size(max = 64, message = "归属地不能超过 64 个字符")
    @Schema(description = "归属地", example = "本地")
    private String region;

    @Pattern(regexp = "^$|^(DID|FIXED|MOBILE)$", message = "号码类型只支持 DID、FIXED、MOBILE")
    @Schema(description = "号码类型", example = "DID")
    private String numberType;

    @Schema(description = "是否只做干跑；默认 true", example = "true")
    private Boolean dryRun = Boolean.TRUE;
}
