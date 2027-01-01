package com.itxinfei.callcenter.aster.pojo.vo.summary;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 通话摘要详情出参（比列表多「判定依据」）。
 *
 * <p>DEC-17：{@code /summary/{callId}} 原来直接返回 {@code CallSummaryDO}，基类内部字段（租户、创建部门/人、
 * 删除时间、扩展参数等）一并外泄；本 VO 只保留详情页要用的字段。</p>
 *
 * <p>{@code createTime} 保留：详情页显示「生成时间」（{@code views/calling/summary/index.vue}），
 * 与列表页 {@link SummaryListVO} 同名字段。字段口径与前端 `SummaryDetail` 契约一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 通话摘要详情")
public class SummaryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "摘要ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "AI 摘要正文")
    private String summary;

    @Schema(description = "意向等级 A高/B中/C低/N无意向或未识别")
    private String intentLevel;

    @Schema(description = "意向标签文案")
    private String intentLabel;

    @Schema(description = "判定依据")
    private String reason;

    @Schema(description = "生成所用模型标识")
    private String modelName;

    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "生成时间")
    private LocalDateTime createTime;
}
