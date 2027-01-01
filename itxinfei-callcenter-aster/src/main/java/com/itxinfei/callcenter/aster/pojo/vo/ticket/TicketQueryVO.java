package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 工单查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class TicketQueryVO {

    @Schema(description = "标题/工单号/号码，模糊匹配")
    private String keyword;

    @Schema(description = "状态：1 待派 2 处理中 3 已关闭")
    private Integer status;

    @Schema(description = "处理人")
    private Long assignee;

    @Schema(description = "处理组（技能组ID）")
    private Long assigneeGroup;

    @Schema(description = "是否只看已超 SLA 未关闭的")
    private Boolean overdue;

    @Schema(description = "可见范围：all 全部（默认）/ mine 我的（我负责+我组待认领）/ group 我组待认领")
    private String scope;

    @Schema(description = "当前操作人ID，scope 非 all 时必填")
    private Long operatorId;
}
