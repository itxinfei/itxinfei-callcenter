package com.itxinfei.callcenter.aster.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 监听票据申请入参。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "监听票据申请")
public class MonitorTicketApplyDTO {

    @NotBlank(message = "缺少通话ID")
    @Schema(description = "目标通话ID")
    private String callId;

    @Schema(description = "listen/whisper/barge，留空按 listen")
    private String mode;

    @NotNull(message = "缺少主管坐席")
    @Schema(description = "主管坐席ID")
    private Long supervisorSeat;

    @Schema(description = "申请人用户ID，用于审计；可不传")
    private Long operator;
}
