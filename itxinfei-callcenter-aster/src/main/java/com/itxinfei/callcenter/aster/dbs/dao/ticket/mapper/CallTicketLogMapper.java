package com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketLogDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 工单流转日志 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallTicketLogMapper extends CallcenterBaseMapper<CallTicketLogDO> {
}
