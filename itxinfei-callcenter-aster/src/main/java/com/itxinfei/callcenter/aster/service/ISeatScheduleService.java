package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatScheduleQueryVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 坐席排班服务。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ISeatScheduleService {

    /** 排班分页，含坐席与班次的展示字段 */
    Pg<SeatSchedulePageVO> page(SeatScheduleQueryVO query);

    /** 新增排班：同一坐席同一天只允许一条 */
    boolean create(CallSeatScheduleDO schedule);

    boolean updateSchedule(CallSeatScheduleDO schedule);

    boolean delete(Long id);
}
