package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 录音转写文本出参。
 *
 * <p>DEC-17：{@code /cdr/{id}/transcript} 原来直接返回 {@code CallRecordTranscriptDO}，基类内部字段
 * 一并外泄；本 VO 只保留转写展示所需字段（页面用到 {@code createTime}/{@code updateTime}，故保留）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "录音转写文本")
public class CdrTranscriptVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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

    @Schema(description = "已重试次数")
    private Integer retryCount;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;

    @Schema(description = "更新时间，页面展示「更新于」")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
