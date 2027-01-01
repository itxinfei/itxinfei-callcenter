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
 * AI 实时对话轮次出参。
 *
 * <p>DEC-17：{@code /cdr/{id}/turns} 原来直接返回 {@code CallRealtimeTurnDO}，基类内部字段
 * 一并外泄；本 VO 只保留轮次展示与排障所需字段（含页面用到的 {@code createTime}）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "AI 对话轮次")
public class CdrTurnVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "智能体ID")
    private Long agentId;

    @Schema(description = "通话UniqueID，对应 call_info.linked_id")
    private String linkedId;

    @Schema(description = "Asterisk通道名，日志定位用")
    private String channelName;

    @Schema(description = "轮次序号，从1开始递增")
    private Integer seq;

    @Schema(description = "用户本句话")
    private String userText;

    @Schema(description = "模型本轮应答文本，被打断时为截断前已生成部分")
    private String botText;

    @Schema(description = "本轮是否被打断：true 打断（文本不完整）")
    private Boolean interrupted;

    @Schema(description = "本轮双向音频文件ID（对象存储）")
    private Long fileId;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
