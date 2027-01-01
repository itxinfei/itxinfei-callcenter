package com.itxinfei.callcenter.aster.pojo.vo.prompt;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 提示词详情出参。
 *
 * <p>DEC-17：{@code /prompt/{id}} 原来直接返回 {@code AiPromptDO}，基类内部字段（创建部门/人、删除时间、
 * 扩展参数等）一并外泄；本 VO 只保留编辑回填要用的字段。</p>
 *
 * <p>{@code updateUser}/{@code updateTime} 保留：编辑页要显示「最后谁改的、什么时候」，且与既有
 * {@link AiPromptListVO} 同口径——同一列表页两处时间不能一套格式。提示词表无租户字段，不涉及租户口径。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 提示词详情")
public class AiPromptVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "提示词ID")
    private Long id;

    @Schema(description = "提示词KEY，如 INTENT_SYSTEM_PROMPT")
    private String contextKey;

    @Schema(description = "提示词内容")
    private String content;

    @Schema(description = "备注")
    private String note;

    @Schema(description = "更新人")
    private Long updateUser;

    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
