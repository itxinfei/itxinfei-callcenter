package com.itxinfei.callcenter.aster.pojo.vo.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模型下拉项。只暴露选择所需字段，不回显 API Key。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class AgentModelOptionVO {

    @Schema(description = "模型ID")
    private Long id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "厂商")
    private String provider;

    @Schema(description = "模型类型")
    private Integer type;

    @Schema(description = "模型名，传给厂商接口的 model")
    private String model;
}
