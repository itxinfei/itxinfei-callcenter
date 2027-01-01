package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.schedule.CallScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.schedule.ScheduleQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.schedule.ScheduleVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 日程服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallScheduleService extends BaseService<CallScheduleDO> {

    Pg<ScheduleVO> page(ScheduleQueryVO query);

    List<ScheduleVO> listEnabled();

    /**
     * 日程详情出参；不存在直接抛业务异常
     */
    ScheduleVO detail(Long id);

    boolean create(CallScheduleDO schedule);

    boolean updateSchedule(CallScheduleDO schedule);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
