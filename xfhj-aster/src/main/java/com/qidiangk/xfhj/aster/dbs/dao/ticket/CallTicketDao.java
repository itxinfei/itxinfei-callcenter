package com.qidiangk.xfhj.aster.dbs.dao.ticket;

import com.qidiangk.xfhj.aster.dbs.dao.ticket.mapper.CallTicketMapper;
import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallTicketDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;

/**
 * 工单 DAO
 *
 * @author 心飞
 */
@Repository
public class CallTicketDao extends JpowerServiceImpl<CallTicketMapper, CallTicketDO> {
}
