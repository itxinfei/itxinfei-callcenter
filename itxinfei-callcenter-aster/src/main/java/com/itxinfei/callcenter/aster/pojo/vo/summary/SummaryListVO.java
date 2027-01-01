package com.itxinfei.callcenter.aster.pojo.vo.summary;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * AI 通话摘要列表行：摘要本体 + 通话关键信息（号码/时间）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 通话摘要列表行")
public class SummaryListVO {

    @Schema(description = "摘要ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "通道ID")
    private String linkedId;

    @Schema(description = "拨打时间")
    private Date callTime;

    @Schema(description = "意向等级 A高/B中/C低/N无意向或未识别")
    private String intentLevel;

    @Schema(description = "意向标签文案")
    private String intentLabel;

    @Schema(description = "AI 摘要正文")
    private String summary;

    @Schema(description = "生成所用模型标识")
    private String modelName;

    @Schema(description = "生成时间")
    private LocalDateTime createTime;
}
