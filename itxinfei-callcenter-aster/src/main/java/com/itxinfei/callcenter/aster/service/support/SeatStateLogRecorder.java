package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatStateLogDao;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 坐席状态流水埋点：每次状态变更记一段区间，供工时报表聚合。
 *
 * <p>为什么单独一个组件：状态变更点散落在工作台服务（签入/签出/小休/恢复）与两个 AMI 监听里，
 * 埋点本身必须「失败也不影响主流程」——通话状态同步、签入签出都不能因为写流水出错而中断，
 * 所以这里统一兜底吞异常，只打日志。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeatStateLogRecorder {

    private final CallSeatStateLogDao seatStateLogDao;

    /**
     * 记录一次状态变更（seat 已完成 setStatus）。
     *
     * @param seat       已完成状态更新的坐席实体
     * @param fromStatus 变更前状态值，用于识别重复事件（如通道扫描每轮都报通话中）
     */
    public void record(CallSeatDO seat, Integer fromStatus) {
        if (seat == null || seat.getId() == null) {
            return;
        }
        try {
            seatStateLogDao.openSegment(seat, fromStatus, LocalDateTime.now());
        } catch (Exception exception) {
            log.warn("[SeatStateLog] 坐席 {} 状态流水写入失败: {}", seat.getSeatNo(), exception.getMessage());
        }
    }

    /** 启动对账：残留未关闭段在启动时刻收尾，避免跨进程的段把工时算飞 */
    public void closeAllOpenSegments() {
        try {
            int closed = seatStateLogDao.closeAllOpenSegments(LocalDateTime.now());
            if (closed > 0) {
                log.warn("[SeatStateLog] 启动对账：{} 个未关闭状态段已在启动时刻收尾", closed);
            }
        } catch (Exception exception) {
            log.warn("[SeatStateLog] 启动对账失败: {}", exception.getMessage());
        }
    }
}
