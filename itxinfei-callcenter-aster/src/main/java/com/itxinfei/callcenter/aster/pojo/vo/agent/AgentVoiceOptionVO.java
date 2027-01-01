package com.itxinfei.callcenter.aster.pojo.vo.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 音色下拉项
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class AgentVoiceOptionVO {

    @Schema(description = "音色记录ID")
    private Long id;

    @Schema(description = "音色名称")
    private String name;

    @Schema(description = "传给模型的音色值")
    private String voiceId;

    @Schema(description = "所属模型ID")
    private Long modelId;

    @Schema(description = "创建类型 0:模型内置 1:音色克隆 2:音色设计")
    private Integer createType;
}
