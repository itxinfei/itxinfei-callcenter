package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 站内通知出参（分页共用）。
 *
 * <p>DEC-17：{@code /notify/page} 原来直接返回 {@code CallNotifyDO}，基类内部字段（租户、创建部门/人、
 * 删除时间、扩展参数等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code createTime} 保留：列表页用它显示到达时间（{@code views/calling/notify/index.vue}），
 * 与基类同类型同注解。{@code readTime} 是业务字段（不是基类口径），照抄实体的 {@code java.util.Date}
 * 类型，不换序列化形态；收件人、标题、内容、业务主键属运营数据，不做掩码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "站内通知")
public class NotifyVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "收件人用户ID")
    private Long userId;

    @Schema(description = "类型：1 派单 2 组内待认领 3 已被认领 4 工单关闭 5 SLA 催办")
    private Integer type;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "业务类型：ticket")
    private String bizType;

    @Schema(description = "业务主键（工单ID）")
    private Long bizId;

    @Schema(description = "阅读状态 0未读 1已读")
    private Integer readStatus;

    @Schema(description = "阅读时间")
    private Date readTime;

    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @Schema(description = "创建时间（到达时间）")
    private java.time.LocalDateTime createTime;
}
