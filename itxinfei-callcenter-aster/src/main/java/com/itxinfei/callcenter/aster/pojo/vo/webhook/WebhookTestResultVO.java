package com.itxinfei.callcenter.aster.pojo.vo.webhook;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * Webhook 试推结果
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class WebhookTestResultVO {

    @Schema(description = "是否成功（HTTP 2xx）")
    private boolean success;

    @Schema(description = "HTTP 状态码，未发出时为空")
    private Integer statusCode;

    @Schema(description = "对端响应摘要或错误信息")
    private String message;

    @Schema(description = "耗时毫秒")
    private int costMs;
}
