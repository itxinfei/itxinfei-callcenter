package com.itxinfei.callcenter.aster.pojo.vo.ivr;

import tools.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * IVR 流程保存参数
 * <p>
 * flow 以原始 JSON 树承载，避免反序列化成强类型节点时丢掉画布坐标、连线等前端属性。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class IvrFlowSaveVO {

    @Schema(description = "路由ID，编辑时必填")
    private Long id;

    @Schema(description = "路由编码")
    private String routeCode;

    @Schema(description = "路由名称")
    private String routeName;

    @Schema(description = "主叫正则")
    private String callingReg;

    @Schema(description = "被叫正则")
    private String calledReg;

    @Schema(description = "流程类型 1:呼入 2:呼出")
    private Integer process;

    @Schema(description = "优先级 0-10")
    private Integer priority;

    @Schema(description = "是否启用")
    private Boolean status;

    @Schema(description = "配置类型 1:主流程 2:子流程")
    private Integer type;

    @Schema(description = "流程节点数组")
    private JsonNode flow;
}
