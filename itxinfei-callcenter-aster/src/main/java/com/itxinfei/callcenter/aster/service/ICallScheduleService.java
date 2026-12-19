package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.schedule.ScheduleQueryVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 日程服务
 *
 * @author itxinfei
 */
public interface ICallScheduleService extends BaseService<CallScheduleDO> {

    Pg<CallScheduleDO> page(ScheduleQueryVO query);

    List<CallScheduleDO> listEnabled();

    boolean create(CallScheduleDO schedule);

    boolean updateSchedule(CallScheduleDO schedule);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
