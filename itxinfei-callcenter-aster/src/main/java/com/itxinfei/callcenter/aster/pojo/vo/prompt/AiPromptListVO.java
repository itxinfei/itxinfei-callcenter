package com.itxinfei.callcenter.aster.pojo.vo.prompt;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 提示词列表项：只带内容摘要，全文走详情，避免列表被长文本撑爆。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 提示词列表项")
public class AiPromptListVO {

    @Schema(description = "提示词ID")
    private Long id;

    @Schema(description = "提示词KEY")
    private String contextKey;

    @Schema(description = "内容摘要（截断）")
    private String contentSummary;

    @Schema(description = "备注")
    private String note;

    @Schema(description = "更新人")
    private Long updateUser;

    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
