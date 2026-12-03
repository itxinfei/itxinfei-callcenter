package com.itxinfei.xfhj.aster.dbs.dao.ticket;

import com.itxinfei.xfhj.aster.dbs.dao.ticket.mapper.CallTicketLogMapper;
import com.itxinfei.xfhj.aster.dbs.entity.ticket.CallTicketLogDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * 工单流转日志 DAO
 *
 * @author 心飞
 */
@Repository
public class CallTicketLogDao extends JpowerServiceImpl<CallTicketLogMapper, CallTicketLogDO> {
}
