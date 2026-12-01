package com.qidiangk.xfhj.aster.dbs.dao.ticket.mapper;

import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallTicketLogDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 工单流转日志 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallTicketLogMapper extends JpowerBaseMapper<CallTicketLogDO> {
}
