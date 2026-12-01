package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.schedule.CallScheduleDO;
import com.qidiangk.xfhj.aster.pojo.vo.schedule.ScheduleQueryVO;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;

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
