package com.itxinfei.callcenter.aster.pojo.vo.ivr;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IVR 流程详情
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class IvrFlowDetailVO {

    @Schema(description = "路由ID")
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

    @Schema(description = "优先级")
    private Integer priority;

    @Schema(description = "状态")
    private Boolean status;

    @Schema(description = "配置类型 1:主流程 2:子流程")
    private Integer type;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @Schema(description = "流程节点数组")
    private JsonNode flow;
}
