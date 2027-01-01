package com.itxinfei.callcenter.aster.pojo.dto.line;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 线路开通请求。
 * <p>
 * 默认 dryRun=true，只有显式传 false 才允许真实开通。真实供应商接入前，非 mock 供应商
 * 会直接返回“未实现”，不会产生外部副作用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "线路开通请求")
public class LineProvisionDTO {

    @Schema(description = "供应商标识；为空时使用当前激活供应商", example = "mock")
    private String provider;

    @Schema(description = "本地中继ID", example = "1")
    private Long trunkId;

    @Size(max = 64, message = "中继名称不能超过 64 个字符")
    @Schema(description = "本地中继名称", example = "测试中继")
    private String trunkName;

    @Pattern(regexp = "^$|^[0-9+*#]{2,32}$", message = "线路号码只允许数字、+、*、#")
    @Schema(description = "线路号码/主叫号码", example = "400000000")
    private String lineNumber;

    @Schema(description = "对接方式 IP/AUTH", example = "IP")
    private String connectType;

    @Size(max = 128, message = "对端地址不能超过 128 个字符")
    @Schema(description = "对端地址", example = "127.0.0.1")
    private String host;

    @Min(value = 1, message = "端口需在 1-65535 之间")
    @Max(value = 65535, message = "端口需在 1-65535 之间")
    @Schema(description = "对端端口", example = "5060")
    private Integer port;

    @Size(max = 64, message = "认证账号不能超过 64 个字符")
    @Schema(description = "认证账号")
    private String authUsername;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "认证密码，只写不读", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String authPassword;

    @Schema(description = "供应商私有参数，按真实契约解释")
    private Map<String, Object> attributes = new LinkedHashMap<>();

    @Schema(description = "是否只做干跑；默认 true", example = "true")
    private Boolean dryRun = Boolean.TRUE;
}
