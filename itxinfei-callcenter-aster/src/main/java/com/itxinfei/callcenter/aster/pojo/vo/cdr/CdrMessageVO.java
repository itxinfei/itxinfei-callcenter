package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 通话对话明细出参。
 *
 * <p>DEC-17：{@code /cdr/{id}/messages} 原来直接返回 {@code CallInfoDetailDO}，基类内部字段
 * 一并外泄；本 VO 只保留对话展示所需字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "对话明细")
public class CdrMessageVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "消息ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "转接ID")
    private Long transferId;

    @Schema(description = "消息类型")
    @Dict(name = "CALL_MESSAGE_TYPE")
    private Integer type;

    @Schema(description = "录音文件ID")
    private Long fileId;

    @Schema(description = "消息内容")
    private String message;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
