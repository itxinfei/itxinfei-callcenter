package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 供应商用量汇总结果。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "供应商用量汇总结果")
public class LineUsageResult {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "是否为模拟结果")
    private boolean simulated;

    @Schema(description = "总呼叫数")
    private Long totalCalls;

    @Schema(description = "接通数")
    private Long connectedCalls;

    @Schema(description = "总通话时长，秒")
    private Long totalDurationSeconds;

    @Schema(description = "总费用，分")
    private Long totalFeeFen;

    @Schema(description = "币种")
    private String currency;

    @Schema(description = "结果说明")
    private String message;

    @Schema(description = "安全的诊断明细")
    @Builder.Default
    private Map<String, Object> details = new LinkedHashMap<>();

    public static LineUsageResult unsupported(String provider, String message) {
        return LineUsageResult.builder()
                .provider(provider)
                .success(false)
                .simulated(false)
                .message(message)
                .build();
    }
}
