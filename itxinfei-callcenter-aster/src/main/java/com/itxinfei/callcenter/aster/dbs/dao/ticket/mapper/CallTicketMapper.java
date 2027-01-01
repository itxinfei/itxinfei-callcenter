package com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 工单 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallTicketMapper extends CallcenterBaseMapper<CallTicketDO> {
}
