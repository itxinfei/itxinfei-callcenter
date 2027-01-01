package com.itxinfei.callcenter.aster.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 点击外呼请求。
 * <p>
 * 先振铃坐席终端，坐席接听后由 from-internal 拨叫 target，最终把两路桥接。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "点击外呼请求")
public class CallControlOriginateDTO {

    @NotNull(message = "坐席ID不能为空")
    @Schema(description = "坐席ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long seatId;

    @NotBlank(message = "被叫号码不能为空")
    @Pattern(regexp = "^[0-9*#+]{2,32}$", message = "被叫号码只允许数字、*、#、+")
    @Schema(description = "被叫号码或分机号", example = "3001", requiredMode = Schema.RequiredMode.REQUIRED)
    private String target;

    /**
     * auto：优先已注册的 WebRTC 端点，其次 UDP 端点；web：H5；udp：物理话机/开源客户端。
     */
    @Pattern(regexp = "^(auto|web|udp)$", message = "device 只能是 auto、web、udp")
    @Schema(description = "坐席终端类型：auto/web/udp，默认 auto", example = "web")
    private String device = "auto";

    @Pattern(regexp = "^[0-9*#+]{2,32}$", message = "主叫号码格式不正确")
    @Schema(description = "主叫号码，默认坐席分机号", example = "2002")
    private String callerId;

    @Min(value = 5, message = "振铃超时不能小于 5 秒")
    @Max(value = 120, message = "振铃超时不能大于 120 秒")
    @Schema(description = "坐席振铃超时秒数，默认 30", example = "30")
    private Integer timeout = 30;
}
