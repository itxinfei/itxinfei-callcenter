package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 调用线路供应商适配器时的上下文。租户只能来自登录令牌，不能由请求体指定。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路供应商调用上下文")
public class LineProviderContext {

    @Schema(description = "当前租户编码")
    private String tenantCode;

    @Schema(description = "可选，指定某条中继时传入")
    private Long trunkId;
}
