package com.itxinfei.callcenter.aster.service.line.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商用量查询命令。
 * <p>
 * 只做用量/话单汇总查询，不触发开通、不修改号码状态。真实实现必须按供应商要求做
 * 时间范围、分页或异步任务，不能一次拉全量话单。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "供应商用量查询命令")
public class LineUsageCommand {

    @Schema(description = "供应商标识")
    private String provider;

    @Schema(description = "当前租户编码")
    private String tenantCode;

    @Schema(description = "本地中继ID；为空时查询当前供应商全部")
    private Long trunkId;

    @Schema(description = "开始时间，含")
    private LocalDateTime beginTime;

    @Schema(description = "结束时间，不含")
    private LocalDateTime endTime;

    @Schema(description = "是否只做干跑；默认 true")
    @Builder.Default
    private Boolean dryRun = Boolean.TRUE;
}
