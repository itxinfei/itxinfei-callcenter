package com.itxinfei.callcenter.aster.pojo.vo.webhook;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

/**
 * Webhook 试推入参
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class WebhookTestVO {

    @Schema(description = "目标地址，必须 http/https")
    @NotEmpty(message = "推送地址不能为空")
    private String url;

    @Schema(description = "签名密钥，留空则不签名")
    private String secret;

    @Schema(description = "事件编码，默认 test")
    private String event;
}
