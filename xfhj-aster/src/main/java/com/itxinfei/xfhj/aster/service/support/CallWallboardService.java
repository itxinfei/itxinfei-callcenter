package com.itxinfei.xfhj.aster.service.support;

import com.itxinfei.xfhj.aster.pojo.vo.monitor.RealtimeMonitorVO;
import com.itxinfei.xfhj.aster.pojo.vo.monitor.WallboardVO;
import com.itxinfei.xfhj.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.xfhj.aster.pojo.vo.sla.SlaQueueVO;
import com.itxinfei.xfhj.aster.pojo.vo.sla.SlaReportVO;
import com.itxinfei.xfhj.aster.service.ICallMonitorService;
import com.itxinfei.xfhj.aster.service.ICallSlaService;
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
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallWallboardService {

    /** 队列指标最多带多少行，超出截断（大屏不是明细页） */
    private static final int MAX_QUEUE_ROWS = 50;

    private final ICallMonitorService callMonitorService;
    private final ICallSlaService callSlaService;

    public WallboardVO board() {
        RealtimeMonitorVO realtime = callMonitorService.realtime(false);

        WallboardVO vo = new WallboardVO();
        vo.setGeneratedAt(realtime.getGeneratedAt());
        vo.setSummary(realtime.getSummary());
        vo.setSeats(realtime.getSeats());
        vo.setSessions(realtime.getSessions());
        vo.setSessionCount(realtime.getSessionCount());

        SlaReportVO sla = todaySla();
        vo.setToday(toToday(sla));
        vo.setQueues(mergeQueues(realtime.getQueues(), sla));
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

    private WallboardVO.Today toToday(SlaReportVO sla) {
        WallboardVO.Today today = new WallboardVO.Today();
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
    private List<WallboardVO.QueueBoard> mergeQueues(List<SeatWorkbenchVO.QueueRow> rows, SlaReportVO sla) {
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
            fillSla(board, slaByName.remove(row.getQueueName()));
            boards.add(board);
        }
        // SLA 多出来的队列（成员信息缺失，只展示今日指标）
        for (SlaQueueVO item : slaByName.values()) {
            WallboardVO.QueueBoard board = new WallboardVO.QueueBoard();
            board.setQueueName(item.getQueueName());
            board.setShowName(item.getQueueName());
            fillSla(board, item);
            boards.add(board);
        }
        return boards;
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
