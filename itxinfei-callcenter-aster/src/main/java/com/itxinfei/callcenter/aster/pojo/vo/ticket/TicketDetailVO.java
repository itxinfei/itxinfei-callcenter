package com.itxinfei.callcenter.aster.pojo.vo.ticket;

import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketLogDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 工单详情：工单本体 + 全部流转记录
 *
 * @author itxinfei
 */
@Data
@Schema(description = "工单详情")
public class TicketDetailVO {

    @Schema(description = "工单")
    private CallTicketDO ticket;

    @Schema(description = "流转记录，按时间正序")
    private List<CallTicketLogDO> logs;

    @Schema(description = "客户档案，未挂档案时为空")
    private CallCustomerDO customer;
}
