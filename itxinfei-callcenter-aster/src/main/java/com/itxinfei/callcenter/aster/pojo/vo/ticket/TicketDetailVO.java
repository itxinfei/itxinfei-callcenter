package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import com.itxinfei.callcenter.aster.pojo.vo.customer.CustomerVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 工单详情：工单本体 + 全部流转记录 + 客户档案。
 *
 * <p>DEC-17：原来三个字段直接内嵌实体（{@code CallTicketDO}/{@code CallTicketLogDO}/{@code CallCustomerDO}），
 * 基类内部字段一并外泄；现在一律换成 VO，客户档案沿用 {@link CustomerVO}（号码脱敏）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "工单详情")
public class TicketDetailVO {

    @Schema(description = "工单")
    private TicketVO ticket;

    @Schema(description = "流转记录，按时间正序")
    private List<TicketLogVO> logs;

    @Schema(description = "客户档案，未挂档案时为空")
    private CustomerVO customer;
}
