package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 线路开通/回收结果。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路开通/回收结果")
public class LineProvisionResult {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "是否为模拟结果")
    private boolean simulated;

    @Schema(description = "供应商侧引用ID，后续查询/释放使用")
    private String providerRef;

    @Schema(description = "Asterisk 端点ID；没有真实端点时为空")
    private String endpoint;

    @Schema(description = "开通/回收的号码")
    @Builder.Default
    private List<String> dids = new ArrayList<>();

    @Schema(description = "结果说明")
    private String message;

    @Schema(description = "安全的诊断明细")
    @Builder.Default
    private Map<String, Object> details = new LinkedHashMap<>();

    public static LineProvisionResult unsupported(String provider, String message) {
        return LineProvisionResult.builder()
                .provider(provider)
                .success(false)
                .simulated(false)
                .message(message)
                .build();
    }
}
