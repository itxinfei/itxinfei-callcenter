package com.itxinfei.callcenter.aster.dbs.dao.ivr;

import com.mybatisflex.core.query.QueryMethods;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.OutCallStatusEnum;
import com.itxinfei.callcenter.aster.constants.TaskStartWayEnum;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper.OutTaskMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.util.List;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class OutTaskDao extends CallcenterCrudService<OutTaskMapper, OutTaskDO> {

    public List<OutTaskDO> listIdTime() {
        return getMapper().selectListIdTimes(Wrappers.getQueryWrapper()
                .select(OutTaskDO::getId, OutTaskDO::getTimes, OutTaskDO::getWeeks, OutTaskDO::getWeekendTimes, OutTaskDO::getIsWeekend)
                .eq(OutTaskDO::getStatus, TaskStatusEnum.ENABLE.getStatus())
                .and(QueryMethods.exists(QueryMethods.selectOne().from(OutTaskCallDO.class).where(OutTaskCallDO::getTaskId).eq(OutTaskDO::getId)
                        .and(and -> {
                            and.eq(OutTaskCallDO::getStatus, OutCallStatusEnum.UN_PLAYING.getValue())
                                    .or(or -> {
                                        or.eq(OutTaskDO::getIsReCall, 1)
                                                .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYED.getValue())
                                                .and(OutTaskCallDO::getCount).lt(OutTaskDO::getReCallNum)
                                                .ne(OutTaskCallDO::getCallResult, CallHangStateEnum.NORMALLY.getValue());
                                    });
                        })))
                .orderBy(OutTaskDO::getPriorities).asc());
    }

    /**
     * 查询所有进行中的任务，按优先级从小到大排队。
     */
    public List<OutTaskDO> listDispatchable() {
        return getMapper().selectListByQuery(Wrappers.getQueryWrapper()
                .eq(OutTaskDO::getStatus, TaskStatusEnum.ENABLE)
                .orderBy(OutTaskDO::getPriorities, true)
                .orderBy(OutTaskDO::getId, true));
    }

    /**
     * 查询到了开始日期、但还没有启动过的定时任务。
     * <p>是否落在时间窗内由调度器再判断，避免把「日期到了但今天不是允许的星期」直接拉起。
     */
    public List<OutTaskDO> listTimedCandidates(LocalDate today) {
        return getMapper().selectListByQuery(Wrappers.getQueryWrapper()
                .eq(OutTaskDO::getStatus, TaskStatusEnum.DISABLE)
                .eq(OutTaskDO::getStartWay, TaskStartWayEnum.TIMING)
                .eq(OutTaskDO::getAutoStarted, Boolean.FALSE)
                .le(OutTaskDO::getStartDate, today)
                .orderBy(OutTaskDO::getPriorities, true)
                .orderBy(OutTaskDO::getId, true));
    }

    /**
     * 标记任务已经启动过，防止暂停后被定时器再次自动拉起。
     */
    public int markStarted(Long id) {
        return getMapper().markStarted(id);
    }

    /**
     * 定时启动：仅当任务仍未开始且从未启动过时，原子置为进行中。
     */
    public int activateTimed(Long id) {
        return getMapper().activateTimed(id);
    }

    /**
     * 结束后的任务重新导入号码时，清掉「已启动过」标记，允许定时器再次自动拉起。
     */
    public int resetAutoStarted(Long id) {
        return getMapper().resetAutoStarted(id);
    }

    /**
     * 调度器自动结束仍处于进行中的任务。
     */
    public int finishRunning(Long id) {
        return getMapper().finishRunning(id);
    }

}
