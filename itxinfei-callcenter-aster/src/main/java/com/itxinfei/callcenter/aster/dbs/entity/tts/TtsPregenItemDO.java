package com.itxinfei.callcenter.aster.dbs.entity.tts;

import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * TTS 预生成明细：一条文本一行，独立记录状态与结果，支撑单条重试与进度展示。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "tts_pregen_item")
@EqualsAndHashCode(callSuper = true)
public class TtsPregenItemDO extends TenantEntity {

    /**
     * 记录唯一ID。
     */
    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "记录唯一ID")
    private Long id;

    /**
     * 批次ID。
     */
    @Schema(description = "批次ID")
    private Long taskId;

    /**
     * 批次内序号，决定结果展示顺序。
     */
    @Schema(description = "批次内序号")
    private Integer seq;

    /**
     * 合成文本。
     */
    @Schema(description = "合成文本")
    private String content;

    /**
     * 语音名称；为空时后端自动命名。
     */
    @Schema(description = "语音名称")
    private String name;

    /**
     * 语音用途：0-通用，1-IVR放音，2-排队音，3-提示音。
     */
    @Schema(description = "语音用途")
    private Integer purpose;

    /**
     * 模型；为空用默认。
     */
    @Schema(description = "模型")
    private String model;

    /**
     * 音色；为空用默认。
     */
    @Schema(description = "音色")
    private String voice;

    /**
     * 采样率。
     */
    @Schema(description = "采样率")
    private Integer sampleRate;

    /**
     * 状态：0-待处理，1-执行中，2-成功，3-失败。
     */
    @Schema(description = "状态：0-待处理，1-执行中，2-成功，3-失败")
    private Integer status;

    /**
     * 合成后的语音库记录ID。
     */
    @Schema(description = "语音库记录ID")
    private Long voiceFileId;

    /**
     * 合成后的语音名称。
     */
    @Schema(description = "语音名称")
    private String voiceName;

    /**
     * 失败原因。
     */
    @Schema(description = "失败原因")
    private String errorMessage;

    /**
     * 已重试次数。
     */
    @Schema(description = "已重试次数")
    private Integer retryCount;
}
