package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 线路测试结果。失败也是正常业务结果，不抛异常，便于管理端展示具体原因。
 *
 * @author itxinfei（心飞为你飞）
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

    /**
     * 统一失败结果：失败不是异常，管理端要能看到原因；没有真实调用，所以 simulated=true。
     */
    public static LineProviderTestResult failure(String provider, String mode, String message) {
        return LineProviderTestResult.builder()
                .provider(provider)
                .mode(mode)
                .success(false)
                .simulated(true)
                .latencyMs(0L)
                .message(message)
                .build();
    }

    /**
     * 统一“模拟成功”结果：只代表配置或干跑检查通过，没有产生真实通话。
     * 真实供应商在真正发起呼叫并拿到结果后，不要用这个工厂。
     */
    public static LineProviderTestResult simulatedSuccess(String provider, String mode, long latencyMs,
                                                          String message, Map<String, Object> details) {
        return LineProviderTestResult.builder()
                .provider(provider)
                .mode(mode)
                .success(true)
                .simulated(true)
                .latencyMs(latencyMs)
                .message(message)
                .details(details)
                .build();
    }
}
