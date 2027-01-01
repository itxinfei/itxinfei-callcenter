package com.itxinfei.callcenter.aster.pojo.dto.line;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商用量查询请求。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "供应商用量查询请求")
public class LineUsageDTO {

    @Schema(description = "供应商标识；为空时使用当前激活供应商", example = "mock")
    private String provider;

    @Schema(description = "本地中继ID；为空时查询当前供应商全部")
    private Long trunkId;

    @Schema(description = "开始时间，含", example = "2026-11-01T00:00:00")
    private LocalDateTime beginTime;

    @Schema(description = "结束时间，不含", example = "2026-12-01T00:00:00")
    private LocalDateTime endTime;

    @Schema(description = "是否只做干跑；默认 true", example = "true")
    private Boolean dryRun = Boolean.TRUE;

    @AssertTrue(message = "结束时间必须晚于开始时间")
    public boolean isTimeRangeValid() {
        return beginTime == null || endTime == null || endTime.isAfter(beginTime);
    }
}
