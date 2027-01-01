package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 供应商侧号码资源。
 * <p>
 * 这是“运营商手里能开出来的号码”，不是本地 {@code call_did} 绑定关系。真实接入后，
 * 预留成功再写本地 DID，释放前必须先确认本地没有路由/任务引用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "供应商侧号码资源")
public class LineNumberInfo {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "号码")
    private String number;

    @Schema(description = "供应商侧引用ID")
    private String providerRef;

    @Schema(description = "状态 AVAILABLE/RESERVED/IN_USE/DISABLED")
    private String status;

    @Schema(description = "号码类型 DID/FIXED/MOBILE")
    private String numberType;

    @Schema(description = "归属地")
    private String region;

    @Schema(description = "月租，分")
    private Long monthlyFeeFen;

    @Schema(description = "是否为模拟号码")
    private boolean simulated;

    @Schema(description = "供应商私有属性，不能包含密钥")
    @Builder.Default
    private Map<String, Object> attributes = new LinkedHashMap<>();
}
