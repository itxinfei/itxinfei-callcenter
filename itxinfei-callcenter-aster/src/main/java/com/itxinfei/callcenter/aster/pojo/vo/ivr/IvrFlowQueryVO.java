package com.itxinfei.callcenter.aster.pojo.vo.ivr;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * IVR 流程路由查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class IvrFlowQueryVO {

    @Schema(description = "路由编码，模糊匹配")
    private String routeCode;

    @Schema(description = "路由名称，模糊匹配")
    private String routeName;

    @Schema(description = "流程类型 1:呼入 2:呼出")
    private Integer process;

    @Schema(description = "配置类型 1:主流程 2:子流程")
    private Integer type;

    @Schema(description = "是否启用")
    private Boolean status;
}
