package com.itxinfei.callcenter.aster.pojo.vo.eval;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务评价记录出参（明细分页）。
 *
 * <p>DEC-17：{@code GET /service-eval/record/page} 原来直接返回 {@code Pg<ServiceEvalRecordDO>}，
 * 基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code rawKey} 是客户按下的原始键位，换口径后是唯一证据，必须留；客户号码属运营数据不做掩码。
 * {@code createTime} 是基类里页面要用的展示字段，用与实体同款的双注解保留。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "服务评价记录")
public class ServiceEvalRecordVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "通话 UniqueID")
    private String callId;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "接听分机或队列名")
    private String extension;

    @Schema(description = "本次使用的评价模式")
    private Integer mode;

    @Schema(description = "客户按下的原始键")
    private String rawKey;

    @Schema(description = "归一化分值 1-5，未评价为空")
    private Integer score;

    @Schema(description = "是否已评价")
    private Boolean evaluated;

    @Schema(description = "渠道：1 按键 2 短信 3 页面")
    private Integer channelType;

    @Schema(description = "文字备注")
    private String comment;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
