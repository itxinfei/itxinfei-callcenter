package com.itxinfei.callcenter.aster.pojo.vo.prompt;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI 提示词查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 提示词查询条件")
public class AiPromptQueryVO {

    @Schema(description = "提示词KEY，模糊匹配")
    private String contextKey;

    @Schema(description = "备注，模糊匹配")
    private String note;
}
