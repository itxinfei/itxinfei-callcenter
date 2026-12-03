package com.itxinfei.xfhj.aster.service;

import com.itxinfei.xfhj.aster.dbs.entity.schedule.CallScheduleDO;
import com.itxinfei.xfhj.aster.pojo.vo.schedule.ScheduleQueryVO;
import com.itxinfei.xfhj.platform.dbs.service.BaseService;
import com.itxinfei.xfhj.platform.rsp.Pg;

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
