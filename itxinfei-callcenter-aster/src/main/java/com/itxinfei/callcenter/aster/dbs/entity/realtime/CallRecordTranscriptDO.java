package com.itxinfei.callcenter.aster.dbs.entity.realtime;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 录音转写文本：人工坐席通话只有录音没有对话文本，回传后异步送 ASR 转写并落库，
 * 供质检（source=ASR）、通话详情与后续坐席助手使用。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_record_transcript")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallRecordTranscriptDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "通话记录ID（call_info.id）")
    private String callId;

    @Schema(description = "录音文件ID（tb_resource_file.id）")
    private String fileId;

    @Schema(description = "转写引擎")
    private String engine;

    @Schema(description = "状态 0待转写 1成功 2失败")
    private Integer status;

    @Schema(description = "转写全文")
    private String textContent;

    @Schema(description = "识别句数")
    private Integer sentenceCount;

    @Schema(description = "音频时长（秒）")
    private Integer durationSeconds;

    @Schema(description = "转写耗时（毫秒）")
    private Long costMs;

    @Schema(description = "失败原因")
    private String errorMsg;

    @Schema(description = "已重试次数：每次实际送 ASR 前累加，补偿任务据此控制最大重试次数")
    private Integer retryCount;
}
