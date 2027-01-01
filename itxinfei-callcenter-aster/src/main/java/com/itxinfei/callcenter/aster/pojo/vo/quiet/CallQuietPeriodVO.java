package com.itxinfei.callcenter.aster.pojo.vo.quiet;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 租户禁呼时段出参（列表与「当前命中」提示共用）。
 *
 * <p>DEC-17：{@code GET /quiet-period/list}、{@code GET /quiet-period/now} 原来直接返回
 * {@code CallQuietPeriodDO}，基类内部字段一并外泄；本 VO 只保留页面要用的字段与
 * {@code createTime}/{@code updateTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "禁呼时段")
public class CallQuietPeriodVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "时段ID")
    private Long id;

    @Schema(description = "起点，统一为 HH:mm")
    private String startTime;

    @Schema(description = "终点，统一为 HH:mm；起点晚于终点视为跨零点")
    private String endTime;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
