package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 外呼任务查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundTaskQueryVO {

    @Schema(description = "任务名称，模糊匹配")
    private String name;

    @Schema(description = "启动方式 1:手动 2:定时")
    private Integer startWay;

    @Schema(description = "线路端点标识，如 trunk_123")
    private String lineId;

    @Schema(description = "任务状态 0:未开始 1:进行中 2:已结束")
    private Integer status;

    @Schema(description = "呼出模板ID")
    private Long agentRouteId;
}
