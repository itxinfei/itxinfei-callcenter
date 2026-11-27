package com.qidiangk.xfhj.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 线路测试结果。失败也是正常业务结果，不抛异常，便于管理端展示具体原因。
 *
 * @author 心飞
 */
@Data
@Builder
@Schema(description = "线路测试结果")
public class LineProviderTestResult {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "测试类型")
    private String mode;

    @Schema(description = "是否通过")
    private boolean success;

    @Schema(description = "是否为模拟结果；true 表示没有产生真实通话")
    private boolean simulated;

    @Schema(description = "耗时，毫秒")
    private long latencyMs;

    @Schema(description = "结果说明")
    private String message;

    @Schema(description = "安全的诊断明细")
    @Builder.Default
    private Map<String, Object> details = new LinkedHashMap<>();
}
