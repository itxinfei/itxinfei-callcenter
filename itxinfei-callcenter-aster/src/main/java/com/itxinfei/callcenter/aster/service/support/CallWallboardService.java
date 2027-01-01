package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.pojo.vo.monitor.RealtimeMonitorVO;
import com.itxinfei.callcenter.aster.pojo.vo.monitor.WallboardVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaQueueVO;
import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaReportVO;
import com.itxinfei.callcenter.aster.realtime.QueueStatusRegistry;
import com.itxinfei.callcenter.aster.service.ICallMonitorService;
import com.itxinfei.callcenter.aster.service.ICallSlaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 实时大屏聚合。
 *
 * <p>坐席/队列/AI 会话直接复用 {@link ICallMonitorService#realtime}，不另起口径；
 * 再叠一层今日排队/接通指标（{@link ICallSlaService#report} 的当日区间），
 * 让大屏一屏看完「谁在干活 + 今天接得怎么样」。</p>
 *
 * <p>容错：SLA 聚合失败只让今日指标留 0，坐席状态墙照常显示——大屏不能因为报表挂了整页空白。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallWallboardService {

    /** 队列指标最多带多少行，超出截断（大屏不是明细页） */
    private static final int MAX_QUEUE_ROWS = 50;

    private final ICallMonitorService callMonitorService;
    private final ICallSlaService callSlaService;
    private final QueueStatusRegistry queueStatusRegistry;

    public WallboardVO board() {
        RealtimeMonitorVO realtime = callMonitorService.realtime(false);

        WallboardVO vo = new WallboardVO();
        vo.setGeneratedAt(realtime.getGeneratedAt());
        vo.setSummary(realtime.getSummary());
        vo.setSeats(realtime.getSeats());
        vo.setSessions(realtime.getSessions());
        vo.setSessionCount(realtime.getSessionCount());

        SlaReportVO sla = todaySla();
        QueueStatusRegistry.Snapshot live = queueStatusRegistry.snapshot();
        vo.setToday(toToday(sla, live));
        vo.setQueues(mergeQueues(realtime.getQueues(), sla, live));
        return vo;
    }

    /** 今日区间查询；异常降级为 null，由调用方留 0 */
    private SlaReportVO todaySla() {
        LocalDate day = LocalDate.now();
        try {
            return callSlaService.report(day.toString(), day.toString(), null, MAX_QUEUE_ROWS);
        } catch (Exception e) {
            log.warn("[Wallboard] 今日话务指标查询失败，大屏只显示坐席状态==>>err={}", e.getMessage());
            return null;
        }
    }

    private WallboardVO.Today toToday(SlaReportVO sla, QueueStatusRegistry.Snapshot live) {
        WallboardVO.Today today = new WallboardVO.Today();
        today.setCollected(live.collected());
        if (live.collected()) {
            today.setTotalWaiting(Math.max(live.totalWaiting(), 0));
            today.setLongestWaitSeconds(Math.max(live.longestWaitSeconds(), 0));
        }
        if (sla == null) {
            return today;
        }
        today.setQueueJoins(sla.getTotal());
        today.setAnswered(sla.getAnswered());
        today.setAbandoned(sla.getAbandoned());
        today.setAnswerRate(sla.getAnswerRate());
        today.setAbandonRate(sla.getAbandonRate());
        today.setAvgWaitSeconds(sla.getAvgWaitSeconds());
        today.setAvgAbandonSeconds(sla.getAvgAbandonSeconds());
        today.setServiceLevel(sla.getServiceLevel());
        return today;
    }

    /**
     * 合并队列：以实时监控的技能组队列表为主（有成员/可接听数），按物理队列名补今日指标。
     * <p>SLA 里有、工作台没有的队列（技能组已删但事件还在）也补一行，避免漏掉真实进线。</p>
     */
    private List<WallboardVO.QueueBoard> mergeQueues(List<SeatWorkbenchVO.QueueRow> rows, SlaReportVO sla,
                                                      QueueStatusRegistry.Snapshot live) {
        Map<String, SlaQueueVO> slaByName = new LinkedHashMap<>();
        if (sla != null && sla.getQueues() != null) {
            for (SlaQueueVO item : sla.getQueues()) {
                slaByName.put(item.getQueueName(), item);
            }
        }
        List<WallboardVO.QueueBoard> boards = new ArrayList<>();
        for (SeatWorkbenchVO.QueueRow row : rows) {
            WallboardVO.QueueBoard board = new WallboardVO.QueueBoard();
            board.setSkillId(row.getSkillId());
            board.setQueueName(row.getQueueName());
            board.setShowName(row.getShowName());
            board.setMembers(row.getMembers());
            board.setPaused(row.getPaused());
            board.setAvailable(row.getAvailable());
            fillLive(board, live, row.getQueueName());
            fillSla(board, slaByName.remove(row.getQueueName()));
            boards.add(board);
        }
        // SLA 多出来的队列（成员信息缺失，只展示今日指标）
        for (SlaQueueVO item : slaByName.values()) {
            WallboardVO.QueueBoard board = new WallboardVO.QueueBoard();
            board.setQueueName(item.getQueueName());
            board.setShowName(item.getQueueName());
            fillLive(board, live, item.getQueueName());
            fillSla(board, item);
            boards.add(board);
        }
        return boards;
    }

    /** 补此刻排队数/最长等待；未采集（开关关闭或 Asterisk 未连）时保持 null，前端显示「—」 */
    private void fillLive(WallboardVO.QueueBoard board, QueueStatusRegistry.Snapshot live, String queueName) {
        if (!live.collected()) {
            return;
        }
        QueueStatusRegistry.QueueStat stat = live.rows().get(queueName);
        if (stat == null) {
            return;
        }
        board.setWaiting(Math.max(stat.getWaiting(), 0));
        board.setLongestWaitSeconds(Math.max(stat.getLongestWaitSeconds(), 0));
    }

    private void fillSla(WallboardVO.QueueBoard board, SlaQueueVO item) {
        if (item == null) {
            return;
        }
        board.setTotal(item.getTotal());
        board.setAnswered(item.getAnswered());
        board.setAbandoned(item.getAbandoned());
        board.setAnswerRate(item.getAnswerRate());
        board.setAbandonRate(item.getAbandonRate());
        board.setAvgWaitSeconds(item.getAvgWaitSeconds());
        board.setServiceLevel(item.getServiceLevel());
    }
}
