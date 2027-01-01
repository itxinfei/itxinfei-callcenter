package com.itxinfei.callcenter.aster.pojo.vo.webhook;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * Webhook 订阅分页查询条件；分页参数走框架的 PaginationContext，不在这里声明。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class WebhookQueryVO {

    @Schema(description = "订阅名称，模糊匹配")
    private String name;

    @Schema(description = "推送地址，模糊匹配")
    private String url;

    @Schema(description = "是否启用：1 是，0 否")
    private Integer enabled;
}
