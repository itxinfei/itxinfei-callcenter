package com.itxinfei.xfhj.aster.service.impl;

import com.itxinfei.xfhj.aster.pojo.vo.monitor.RealtimeMonitorVO;
import com.itxinfei.xfhj.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.xfhj.aster.realtime.RealtimeCallSession;
import com.itxinfei.xfhj.aster.realtime.RealtimeSessionRegistry;
import com.itxinfei.xfhj.aster.service.ICallMonitorService;
import com.itxinfei.xfhj.aster.service.ICallSeatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.xfhj.platform.util.Fc;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 主管实时监控：坐席与队列直接复用工作台看板口径，实时会话读进程内注册表。
 * <p>不查 AMI、不推送事件，属于“能看清当前状态”的只读快照。</p>
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallMonitorServiceImpl implements ICallMonitorService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int LAST_TEXT_LIMIT = 80;

    private final ICallSeatService callSeatService;
    private final RealtimeSessionRegistry sessionRegistry;

    @Override
    public RealtimeMonitorVO realtime() {
        SeatWorkbenchVO board = callSeatService.board();

        RealtimeMonitorVO vo = new RealtimeMonitorVO();
        vo.setGeneratedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        vo.setSummary(board.getSummary());
        vo.setSeats(board.getSeats());
        vo.setQueues(board.getQueues());

        List<RealtimeMonitorVO.SessionRow> rows = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (RealtimeCallSession session : sessionRegistry.list()) {
            if (session == null || Fc.isBlank(session.getChannelName()) || session.isOver()) {
                continue;
            }
            RealtimeMonitorVO.SessionRow row = new RealtimeMonitorVO.SessionRow();
            row.setChannel(session.getChannelName());
            if (session.getTurnContext() != null && session.getTurnContext().getConfig() != null) {
                row.setAgentId(session.getTurnContext().getConfig().getAgentId());
                row.setModel(session.getTurnContext().getConfig().getModel());
            }
            row.setPhase(session.getPhase() == null ? "" : session.getPhase().name());
            long startedAt = sessionRegistry.startedAt(session.getChannelName());
            row.setStartedAt(startedAt > 0
                    ? Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).format(TIME_FORMAT)
                    : "");
            row.setDurationSeconds(startedAt > 0 ? Math.max(0, (now - startedAt) / 1000) : 0);
            row.setLastUserText(truncate(session.getLastUserText()));
            rows.add(row);
        }
        rows.sort(Comparator.comparingLong(RealtimeMonitorVO.SessionRow::getDurationSeconds).reversed());
        vo.setSessions(rows);
        vo.setSessionCount(rows.size());
        return vo;
    }

    @Override
    public boolean hangupSession(String channel) {
        if (Fc.isBlank(channel)) {
            return false;
        }
        RealtimeCallSession session = sessionRegistry.get(channel.trim());
        if (session == null || session.isOver()) {
            return false;
        }
        session.forceHangup();
        log.info("[Monitor] 主管强制挂断实时会话, channel={}", channel);
        return true;
    }

    private String truncate(String text) {
        if (Fc.isBlank(text)) {
            return "";
        }
        String value = text.trim();
        return value.length() <= LAST_TEXT_LIMIT ? value : value.substring(0, LAST_TEXT_LIMIT) + "…";
    }
}
