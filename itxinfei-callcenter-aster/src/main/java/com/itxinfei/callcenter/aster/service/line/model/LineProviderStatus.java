package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 线路供应商运行状态。
 * <p>
 * healthy 只代表“适配器当前可判断的部分正常”，不代表运营商侧一定可用。真实链路可用性
 * 仍要由后续的注册状态、探测呼叫和话单回传共同判定。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路供应商状态")
public class LineProviderStatus {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "供应商名称")
    private String providerName;

    @Schema(description = "配置是否齐全")
    private boolean configured;

    @Schema(description = "当前判断是否健康")
    private boolean healthy;

    @Schema(description = "状态说明")
    private String message;

    @Schema(description = "检查时间")
    private LocalDateTime checkedAt;

    @Schema(description = "检查耗时，毫秒")
    private Long latencyMs;

    @Schema(description = "安全的诊断明细，不得包含密码、密钥、完整认证串")
    @Builder.Default
    private Map<String, Object> details = new LinkedHashMap<>();
}
