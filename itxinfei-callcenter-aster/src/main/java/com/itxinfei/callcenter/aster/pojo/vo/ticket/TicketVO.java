package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 工单出参（分页、建单返回、详情内嵌本体共用）。
 *
 * <p>DEC-17：{@code /ticket/page}、{@code /ticket/create}、{@code /ticket/create-from-seat} 原来直接返回
 * {@code CallTicketDO}，基类内部字段一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>{@code deadline}/{@code closeTime} 在实体里就是 {@link Date} 且无格式注解，这里照抄类型，
 * 避免换类型后对外序列化形态跟着变。{@code customerId} 是服务端挂档案用的内部关联，前端不用，故不外泄。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "工单")
public class TicketVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "工单号")
    private String ticketNo;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "问题描述")
    private String content;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "关联通话 UniqueID")
    private String callId;

    @Schema(description = "来源：1 来电弹屏 2 手动 3 通话记录")
    private Integer source;

    @Schema(description = "工单分类")
    private String category;

    @Schema(description = "优先级：1 低 2 中 3 高")
    private Integer priority;

    @Schema(description = "状态：1 待派 2 处理中 3 已关闭 4 已作废")
    private Integer status;

    @Schema(description = "处理人")
    private Long assignee;

    @Schema(description = "处理组（技能组ID）")
    private Long assigneeGroup;

    @Schema(description = "创建人")
    private Long creator;

    @Schema(description = "SLA 截止时间")
    private Date deadline;

    @Schema(description = "关闭时间")
    private Date closeTime;

    @Schema(description = "关闭说明")
    private String closeRemark;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
