package com.itxinfei.callcenter.aster.dbs.entity.prompt;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;

/**
 * AI 提示词
 * <p>
 * 全局配置（表内没有 tenant_code），供 IVR 意图识别、信息抽取、情绪识别与用户画像占位符分析复用。
 * 读取侧 {@code MybatisFlexPromptProcessed} 每次按 contextKey 查库，后台改动立即生效，无需清缓存。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "tb_ai_prompt")
@EqualsAndHashCode(callSuper = true)
public class AiPromptDO extends BaseEntity {

    /**
     * 主键
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "提示词ID 不能为空")
    @Schema(description = "提示词ID")
    private Long id;

    /**
     * 提示词KEY，运行期按此取内容；全局唯一（含未删除）
     */
    @Column("context_key")
    @Schema(description = "提示词KEY，如 INTENT_SYSTEM_PROMPT")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "提示词KEY 不能为空")
    private String contextKey;

    /**
     * 提示词内容，支持 {@code {变量}} 占位符，由调用方自行替换
     */
    @Schema(description = "提示词内容")
    @NotBlank(groups = {Validation.Create.class, Validation.Update.class}, message = "提示词内容 不能为空")
    private String content;

    /**
     * 备注：说明这条提示词用在哪、占位符含义
     */
    @Schema(description = "备注")
    private String note;

}
