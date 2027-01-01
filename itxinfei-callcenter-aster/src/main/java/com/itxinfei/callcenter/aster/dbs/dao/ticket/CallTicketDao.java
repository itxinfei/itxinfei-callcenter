package com.itxinfei.callcenter.aster.dbs.dao.ticket;

import com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper.CallTicketMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 工单 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallTicketDao extends CallcenterCrudService<CallTicketMapper, CallTicketDO> {
}
