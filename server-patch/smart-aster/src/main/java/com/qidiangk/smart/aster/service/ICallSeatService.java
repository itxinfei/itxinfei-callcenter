package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.pojo.vo.seat.SeatQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 人工坐席服务
 *
 * @author 心飞
 */
public interface ICallSeatService extends BaseService<CallSeatDO> {

    Pg<CallSeatDO> page(SeatQueryVO query);

    boolean create(CallSeatDO seat);

    boolean updateSeat(CallSeatDO seat);

    boolean changeStatus(Long id, SeatStatusEnum status);

    boolean bindExtension(Long id, String extension);
}
