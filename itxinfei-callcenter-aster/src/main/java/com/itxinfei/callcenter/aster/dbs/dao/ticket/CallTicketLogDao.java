package com.itxinfei.callcenter.aster.dbs.dao.ticket;

import com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper.CallTicketLogMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketLogDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 工单流转日志 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallTicketLogDao extends CallcenterCrudService<CallTicketLogMapper, CallTicketLogDO> {
}
