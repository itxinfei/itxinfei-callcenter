package com.itxinfei.callcenter.aster.pojo.vo.knowledge;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 知识库检索试搜入参
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "知识库检索试搜入参")
public class KnowledgeTestDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "检索问题")
    @NotBlank(message = "检索问题不能为空")
    private String query;

    @Schema(description = "返回片段数，覆盖知识库配置的 topNumber")
    @Min(value = 1, message = "返回片段数至少 1")
    @Max(value = 20, message = "试搜最多返回 20 个片段")
    private Integer topNumber;
}
