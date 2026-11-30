package com.qidiangk.xfhj.aster.dbs.dao.ticket;

import com.qidiangk.xfhj.aster.dbs.dao.ticket.mapper.CallTicketLogMapper;
import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallTicketLogDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * 工单流转日志 DAO
 *
 * @author 心飞
 */
@Repository
public class CallTicketLogDao extends JpowerServiceImpl<CallTicketLogMapper, CallTicketLogDO> {
}
