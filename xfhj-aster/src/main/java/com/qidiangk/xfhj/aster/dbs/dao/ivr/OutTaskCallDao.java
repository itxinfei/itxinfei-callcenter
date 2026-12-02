package com.qidiangk.xfhj.aster.dbs.dao.ivr;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateWrapper;
import com.qidiangk.xfhj.aster.constants.CallHangStateEnum;
import com.qidiangk.xfhj.aster.constants.OutCallStatusEnum;
import com.qidiangk.xfhj.aster.dbs.entity.ivr.OutTaskCallDO;
import com.qidiangk.xfhj.aster.dbs.entity.ivr.OutTaskDO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.ivr.mapper.OutTaskCallMapper;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;
import com.qidiangk.xfhj.platform.util.Fc;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * @author mr.g
 */
@Repository
public class OutTaskCallDao extends JpowerServiceImpl<OutTaskCallMapper, OutTaskCallDO> {

    /**
     * 占用待呼号码记录：仅当状态不是「拨打中」时置为「拨打中」，
     * 由数据库单行更新的原子性保证同一记录只会被一个调度占用。
     * <p>同时写入本次尝试时间和实际命中的外呼线路，进程异常退出后可以据此识别长时间停留在「拨打中」的记录。
     *
     * @param id     号码记录ID
     * @param lineId 本次发起使用的外呼线路端点标识
     * @return true=占用成功；false=记录已处于拨打中
     */
    public boolean markPlaying(Long id, String lineId) {
        return getMapper().updateByQuery(UpdateWrapper.of(OutTaskCallDO.class)
                        .set(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue())
                        .set(OutTaskCallDO::getCallTime, LocalDateTime.now(ZoneId.of("Asia/Shanghai")))
                        .set(OutTaskCallDO::getLineId, lineId)
                        .toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getId, id)
                        .ne(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue())) > 0;
    }

    /**
     * 标记命中禁呼名单：状态推进到「已拨打」并打拦截标记，避免下一轮重复取号；
     * 仅当记录仍是「未拨打」时生效，不会覆盖已发起的呼叫。
     *
     * @param id 号码记录ID
     * @return true=标记成功
     */
    public boolean markDncBlocked(Long id) {
        return getMapper().updateByQuery(UpdateWrapper.of(OutTaskCallDO.class)
                        .set(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYED.getValue())
                        .set(OutTaskCallDO::getDncBlocked, Boolean.TRUE).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getId, id)
                        .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.UN_PLAYING.getValue())) > 0;
    }

    /**
     * 回滚占用状态：仅当记录仍处于「拨打中」时还原为占用前的状态，避免覆盖呼叫结束后写入的结果。
     *
     * @param id     号码记录ID
     * @param status 占用前的状态，为空时兜底还原为「未拨打」
     */
    public void restoreStatus(Long id, Integer status) {
        getMapper().updateByQuery(UpdateWrapper.of(OutTaskCallDO.class)
                        .set(OutTaskCallDO::getStatus, Fc.toInt(status, OutCallStatusEnum.UN_PLAYING.getValue())).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(OutTaskCallDO::getId, id)
                        .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue()));
    }

    /**
     * 当前拨打中的号码数量。
     */
    public int countPlaying(Long taskId) {
        return getMapper().countPlaying(taskId);
    }

    /**
     * 回收长时间未回写的「拨打中」记录，释放被占用的并发位。
     *
     * @param threshold 早于该时间的占用记录视为异常
     * @return 实际回收条数
     */
    public int recoverStalePlaying(LocalDateTime threshold) {
        return getMapper().recoverStalePlaying(threshold);
    }

    /**
     * 是否还有需要调度的工作：未拨打、拨打中，或满足重呼条件但还没到重呼时间的号码。
     * <p>与 {@link #nextCallable} 的区别是不按重呼时间过滤，用于避免任务在等重呼窗口时被误判结束。
     */
    public boolean hasPendingWork(OutTaskDO task) {
        boolean recall = Boolean.TRUE.equals(task.getIsReCall())
                && task.getReCallStatus() != null && !task.getReCallStatus().isEmpty()
                && task.getReCallNum() != null && task.getReCallNum() > 0;
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(OutTaskCallDO::getTaskId, task.getId())
                .and(and -> {
                    and.eq(OutTaskCallDO::getStatus, OutCallStatusEnum.UN_PLAYING.getValue())
                            .or((java.util.function.Consumer<QueryWrapper>) or ->
                                    or.eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYING.getValue()));
                    if (recall) {
                        List<Integer> results = task.getReCallStatus().stream()
                                .filter(Fc::notNull)
                                .toList();
                        if (!results.isEmpty()) {
                            and.or((java.util.function.Consumer<QueryWrapper>) or -> or
                                    .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYED.getValue())
                                    .lt(OutTaskCallDO::getCount, task.getReCallNum())
                                    .in(OutTaskCallDO::getCallResult, results));
                        }
                    }
                });
        return getMapper().selectCountByQuery(wrapper) > 0;
    }

    /**
     * 取下一条可拨号码：
     * <ol>
     *   <li>优先取未拨打号码；</li>
     *   <li>任务开启失败重呼时，再取结果命中重呼规则、次数未用完、且已超过重呼间隔的已拨打号码。</li>
     * </ol>
     * 这里不直接改状态，真正的抢占交给 {@link #markPlaying(Long, String)}。
     */
    public OutTaskCallDO nextCallable(OutTaskDO task, LocalDateTime now) {
        // 先取从未拨过的号码。不能把未拨和重呼放进同一个 OR 再按 id 排序，
        // 否则 id 较小的重呼号码会长期压住新号码，任务看起来一直在重呼。
        OutTaskCallDO waiting = getMapper().selectOneByQuery(Wrappers.getQueryWrapper()
                .eq(OutTaskCallDO::getTaskId, task.getId())
                .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.UN_PLAYING.getValue())
                .orderBy(OutTaskCallDO::getId, true)
                .limit(1));
        if (waiting != null) {
            return waiting;
        }

        boolean recall = Boolean.TRUE.equals(task.getIsReCall())
                && task.getReCallStatus() != null && !task.getReCallStatus().isEmpty()
                && task.getReCallNum() != null && task.getReCallNum() > 0;
        if (!recall) {
            return null;
        }
        List<Integer> results = task.getReCallStatus().stream()
                .filter(Fc::notNull)
                .toList();
        if (results.isEmpty()) {
            return null;
        }
        int minutes = Fc.toInt(task.getReCallMinutes(), 5);
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(OutTaskCallDO::getTaskId, task.getId())
                .eq(OutTaskCallDO::getStatus, OutCallStatusEnum.PLAYED.getValue())
                .lt(OutTaskCallDO::getCount, task.getReCallNum())
                .ne(OutTaskCallDO::getCallResult, CallHangStateEnum.NORMALLY.getValue())
                .in(OutTaskCallDO::getCallResult, results)
                .le(OutTaskCallDO::getCallTime, now.minusMinutes(minutes))
                .orderBy(OutTaskCallDO::getId, true)
                .limit(1);
        return getMapper().selectOneByQuery(wrapper);
    }
}
