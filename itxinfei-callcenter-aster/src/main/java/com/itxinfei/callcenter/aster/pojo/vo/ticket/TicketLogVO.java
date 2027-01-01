package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单流转记录出参（详情内嵌）。
 *
 * <p>DEC-17：原来 {@code TicketDetailVO} 直接内嵌 {@code CallTicketDO}/{@code List<CallTicketLogDO>}，
 * 与 {@code CdrDetailVO} 一样把实体当出参用；本 VO 只保留页面要用的字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "工单流转记录")
public class TicketLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "工单ID")
    private Long ticketId;

    @Schema(description = "动作：create/assign/handle/close/comment")
    private String action;

    @Schema(description = "变更前状态")
    private Integer fromStatus;

    @Schema(description = "变更后状态")
    private Integer toStatus;

    @Schema(description = "操作人")
    private Long operator;

    @Schema(description = "操作说明")
    private String remark;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
