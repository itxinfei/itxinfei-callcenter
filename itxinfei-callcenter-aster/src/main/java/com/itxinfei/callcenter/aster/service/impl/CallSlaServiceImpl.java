package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.queue.CallSlaDao;
import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaHourlyVO;
import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaQueueVO;
import com.itxinfei.callcenter.aster.pojo.vo.sla.SlaReportVO;
import com.itxinfei.callcenter.aster.service.ICallSlaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * SLA 报表实现。
 *
 * <p>「服务水平」按行业通用的 20 秒线：20 秒内接通的进队占全部接通的比例。数据全部来自
 * {@code call_queue_event}，没有事件就没有指标，空区间返回全 0 而不是报错。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CallSlaServiceImpl implements ICallSlaService {

    private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);
    /** 服务水平等待阈值（秒），行业内常用的 20s 线 */
    private static final int SERVICE_LEVEL_SECONDS = 20;
    private static final int MAX_QUEUE_ROWS = 200;

    private final CallSlaDao callSlaDao;

    @Override
    public SlaReportVO report(String begin, String end, String queueName, int limit) {
        LocalDate startDay = parseDate(begin);
        LocalDate endDay = parseDate(end);
        if (Fc.isBlank(begin)) {
            startDay = endDay;
        }
        if (Fc.isBlank(end)) {
            endDay = startDay;
        }
        CallcenterAssert.isTrue(!startDay.isAfter(endDay), CallcenterError.Business, "结束日期不能早于开始日期");

        LocalDateTime start = startDay.atStartOfDay();
        // 结束日期按闭区间处理，查询条件用次日零点
        LocalDateTime endExclusive = endDay.plusDays(1).atStartOfDay();

        String queue = StrUtilTrim(queueName);
        int maxRows = limit > 0 ? Math.min(limit, MAX_QUEUE_ROWS) : MAX_QUEUE_ROWS;

        SlaReportVO report = new SlaReportVO();
        report.setBegin(startDay.toString());
        report.setEnd(endDay.toString());
        report.setSlots(halfHourly(start, endExclusive, queue));
        report.setQueues(queueRows(start, endExclusive, queue, maxRows));

        Map<String, Object> row = callSlaDao.overview(startDate(start), startDate(endExclusive), queue);
        long total = toLong(row.get("total"));
        long answered = toLong(row.get("answered"));
        long abandoned = toLong(row.get("abandoned"));
        long slaAnswered = toLong(row.get("sla_answered"));
        report.setTotal(total);
        report.setAnswered(answered);
        report.setAbandoned(abandoned);
        report.setAnswerRate(percent(answered, total));
        report.setAbandonRate(percent(abandoned, total));
        report.setAvgWaitSeconds(Math.max(0, toLong(row.get("avg_wait"))));
        report.setAvgAbandonSeconds(Math.max(0, toLong(row.get("avg_abandon"))));
        report.setServiceLevel(percent(slaAnswered, answered));
        return report;
    }

    /**
     * 半小时趋势：DB 只返回有进队的槽位，这里补满 48 桶。
     */
    private List<SlaHourlyVO> halfHourly(LocalDateTime start, LocalDateTime endExclusive, String queue) {
        List<SlaHourlyVO> slots = new ArrayList<>(48);
        for (int slot = 0; slot < 48; slot++) {
            slots.add(new SlaHourlyVO(slot));
        }
        List<Map<String, Object>> rows = callSlaDao.halfHourly(startDate(start), startDate(endExclusive), queue);
        if (rows == null || rows.isEmpty()) {
            return slots;
        }
        for (Map<String, Object> row : rows) {
            long slot = toLong(row.get("h"));
            if (slot < 0 || slot > 47) {
                continue;
            }
            SlaHourlyVO bucket = slots.get((int) slot);
            bucket.setTotal(toLong(row.get("total")));
            bucket.setAnswered(toLong(row.get("answered")));
            bucket.setAbandoned(toLong(row.get("abandoned")));
            bucket.setSlaAnswered(toLong(row.get("sla_answered")));
        }
        return slots;
    }

    private List<SlaQueueVO> queueRows(LocalDateTime start, LocalDateTime endExclusive,
                                       String queue, int limit) {
        List<Map<String, Object>> rows = callSlaDao.queueRows(startDate(start), startDate(endExclusive), queue, limit);
        List<SlaQueueVO> list = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return list;
        }
        for (Map<String, Object> row : rows) {
            SlaQueueVO item = new SlaQueueVO();
            item.setQueueName(row.get("queue_name") == null ? "(未命名队列)" : String.valueOf(row.get("queue_name")));
            long total = toLong(row.get("total"));
            long answered = toLong(row.get("answered"));
            long abandoned = toLong(row.get("abandoned"));
            item.setTotal(total);
            item.setAnswered(answered);
            item.setAbandoned(abandoned);
            item.setAnswerRate(percent(answered, total));
            item.setAbandonRate(percent(abandoned, total));
            item.setAvgWaitSeconds(Math.max(0, toLong(row.get("avg_wait"))));
            item.setServiceLevel(percent(toLong(row.get("sla_answered")), answered));
            list.add(item);
        }
        return list;
    }

    private LocalDate parseDate(String value) {
        if (Fc.isBlank(value)) {
            return LocalDate.now();
        }
        try {
            LocalDate day = LocalDate.parse(value.trim());
            CallcenterAssert.isTrue(!day.isBefore(MIN_DATE) && !day.isAfter(MAX_DATE),
                    CallcenterError.Business, "统计日期超出范围");
            return day;
        } catch (DateTimeParseException e) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "日期格式应为 yyyy-MM-dd");
            return null;
        }
    }

    private String StrUtilTrim(String value) {
        return Fc.isBlank(value) ? null : value.trim();
    }

    private java.util.Date startDate(LocalDateTime dateTime) {
        return java.util.Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }

    /**
     * 百分比，保留两位小数；分母为 0 时按 0 处理
     */
    private double percent(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0D;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
