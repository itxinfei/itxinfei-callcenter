package com.itxinfei.callcenter.aster.pojo.vo.quality;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 质检申诉出参（分页）。
 *
 * <p>DEC-17：{@code /quality/appeal/page} 原来直接返回 {@code QualityAppealDO}；本 VO 只保留页面要用的字段。
 * 号码是申诉快照里的运营数据，不是凭据，按既有口径不掩码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "质检申诉")
public class QualityAppealVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "申诉ID")
    private Long id;

    @Schema(description = "质检记录ID")
    private Long inspectId;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "申诉前总分")
    private Integer originalScore;

    @Schema(description = "申诉状态：1 待处理，2 已通过，3 已驳回")
    private Integer status;

    @Schema(description = "申诉理由")
    private String reason;

    @Schema(description = "复核回复")
    private String reply;

    @Schema(description = "复核后修正总分，为空表示只确认不改动原评分")
    private Integer revisedScore;

    @Schema(description = "复核时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime reviewTime;

    @Schema(description = "复核人")
    private String reviewer;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
