package com.itxinfei.callcenter.aster.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 盲转请求。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "盲转请求")
public class CallControlTransferDTO {

    @NotBlank(message = "转接目标不能为空")
    @Pattern(regexp = "^[0-9*#+]{2,32}$", message = "转接目标只允许数字、*、#、+")
    @Schema(description = "转接目标分机或号码", example = "3002", requiredMode = Schema.RequiredMode.REQUIRED)
    private String target;
}
