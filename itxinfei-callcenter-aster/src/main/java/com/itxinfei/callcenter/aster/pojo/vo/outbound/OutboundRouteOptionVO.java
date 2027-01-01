package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 呼出模板下拉项
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundRouteOptionVO {

    private Long id;

    @Schema(description = "路由编码")
    private String routeCode;

    @Schema(description = "路由名称")
    private String routeName;
}
