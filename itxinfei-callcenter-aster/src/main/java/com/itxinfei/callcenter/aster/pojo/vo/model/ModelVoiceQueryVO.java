package com.itxinfei.callcenter.aster.pojo.vo.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 音色分页查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "音色查询条件")
public class ModelVoiceQueryVO {

    @Schema(description = "所属模型ID")
    private Long modelId;

    @Schema(description = "音色名称，模糊匹配")
    private String name;

    @Schema(description = "创建类型：0 模型内置、1 音色克隆、2 音色设计")
    private Integer createType;
}
