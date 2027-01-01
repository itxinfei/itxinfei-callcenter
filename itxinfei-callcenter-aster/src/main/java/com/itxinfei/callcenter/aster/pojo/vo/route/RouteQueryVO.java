package com.itxinfei.callcenter.aster.pojo.vo.route;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 路由查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class RouteQueryVO {

    @Schema(description = "路由名称，模糊匹配")
    private String name;

    @Schema(description = "路由号码，模糊匹配")
    private String routeNum;

    @Schema(description = "路由方向 1:呼入 2:呼出")
    private Integer type;

    @Schema(description = "目标类型 1:坐席 2:外呼 3:SIP 4:技能组 5:放音 6:IVR")
    private Integer routeType;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
