package com.itxinfei.callcenter.aster.pojo.vo.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模型分页查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "模型查询条件")
public class ModelQueryVO {

    @Schema(description = "模型名称，模糊匹配")
    private String name;

    @Schema(description = "厂商")
    private String provider;

    @Schema(description = "接入协议")
    private String protocol;

    @Schema(description = "模型类型")
    private Integer type;
}
