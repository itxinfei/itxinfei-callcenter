package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 供应商号码预留/释放结果。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "供应商号码预留/释放结果")
public class LineNumberResult {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "是否为模拟结果")
    private boolean simulated;

    @Schema(description = "号码")
    private String number;

    @Schema(description = "供应商侧引用ID")
    private String providerRef;

    @Schema(description = "操作后的状态 AVAILABLE/RESERVED/IN_USE/DISABLED")
    private String status;

    @Schema(description = "结果说明")
    private String message;

    @Schema(description = "安全的诊断明细")
    @Builder.Default
    private Map<String, Object> details = new LinkedHashMap<>();

    public static LineNumberResult unsupported(String provider, String message) {
        return LineNumberResult.builder()
                .provider(provider)
                .success(false)
                .simulated(false)
                .message(message)
                .build();
    }
}
