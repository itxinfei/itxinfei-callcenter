package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.schedule.CallScheduleDO;
import com.qidiangk.smart.aster.pojo.vo.schedule.ScheduleQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

import java.util.List;

/**
 * 日程服务
 *
 * @author 心飞
 */
public interface ICallScheduleService extends BaseService<CallScheduleDO> {

    Pg<CallScheduleDO> page(ScheduleQueryVO query);

    List<CallScheduleDO> listEnabled();

    boolean create(CallScheduleDO schedule);

    boolean updateSchedule(CallScheduleDO schedule);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
