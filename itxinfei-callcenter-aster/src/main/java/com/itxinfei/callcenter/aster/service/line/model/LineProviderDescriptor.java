package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 线路供应商描述。用于管理端展示“有哪些可接、当前能不能用”。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路供应商描述")
public class LineProviderDescriptor {

    @Schema(description = "供应商标识，配置和接口里使用这个值")
    private String code;

    @Schema(description = "供应商名称")
    private String name;

    @Schema(description = "说明")
    private String description;

    @Schema(description = "是否为测试替身，true 表示不会产生真实通话或真实计费")
    private boolean testMode;

    @Schema(description = "适配器是否已实现；false 表示只预留了契约和配置位")
    private boolean implemented;

    @Schema(description = "能力声明")
    private LineProviderCapabilities capabilities;
}
