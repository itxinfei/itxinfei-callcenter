package com.itxinfei.callcenter.aster.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 咨询转 / 三方会议请求。目标既可以是本租户分机，也可以是外部号码。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "咨询转或三方会议请求")
public class CallControlConsultDTO {

    @NotBlank(message = "目标号码不能为空")
    @Pattern(regexp = "^[0-9*#+]{2,32}$", message = "目标只允许数字、*、#、+")
    @Schema(description = "被咨询方或第三方分机/号码", example = "3002", requiredMode = Schema.RequiredMode.REQUIRED)
    private String target;
}
