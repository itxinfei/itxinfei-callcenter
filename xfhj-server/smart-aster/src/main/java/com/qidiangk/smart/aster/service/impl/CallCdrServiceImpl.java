package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.dbs.dao.cdr.CdrDao;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrDetailVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrQueryVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrRecordingVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrStatsVO;
import com.qidiangk.smart.aster.service.ICallCdrService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 通话记录查询实现。只读，数据由呼叫链路写入。
 *
 * @author 心飞
 */
@Service
@RequiredArgsConstructor
public class CallCdrServiceImpl implements ICallCdrService {

    private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);
    private static final Pattern NUMERIC_ID = Pattern.compile("\\d+");
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MINUTE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CdrDao cdrDao;

    @Override
    public Pg<CallInfoDO> page(CdrQueryVO query) {
        JpowerAssert.notNull(query, JpowerError.Business, "查询条件不能为空");
        checkType(query.getType());
        checkOutType(query.getOutType());
        checkState(query.getState());
        checkHangupState(query.getHangupState());
        query.setPhone(trimToNull(query.getPhone()));
        query.setExtension(trimToNull(query.getExtension()));
        query.setChannelLine(trimToNull(query.getChannelLine()));
        query.setLinkedId(trimToNull(query.getLinkedId()));

        Date start = parseDateTime(query.getBeginTime(), false);
        Date end = parseDateTime(query.getEndTime(), true);
        JpowerAssert.isTrue(start == null || end == null || start.before(end), JpowerError.Business,
                "结束时间必须晚于开始时间");
        return cdrDao.page(query, start, end);
    }

    @Override
    public CdrDetailVO detail(Long id) {
        CallInfoDO call = requireCall(id);
        CdrDetailVO detail = new CdrDetailVO();
        BeanUtils.copyProperties(call, detail);
        detail.setMessages(cdrDao.listMessages(id));
        detail.setTransfers(cdrDao.listTransfers(id));
        return detail;
    }

    @Override
    public List<CallInfoDetailDO> messages(Long id) {
        requireCall(id);
        return cdrDao.listMessages(id);
    }

    @Override
    public List<CallTransferInfoDO> transfers(Long id) {
        requireCall(id);
        return cdrDao.listTransfers(id);
    }

    @Override
    public CdrRecordingVO recording(Long id) {
        CallInfoDO call = requireCall(id);
        CdrRecordingVO recording = new CdrRecordingVO();
        String fileId = call.getFileId();
        if (Fc.isBlank(fileId)) {
            return recording;
        }
        recording.setFileId(fileId);
        String trimmed = fileId.trim();
        if (NUMERIC_ID.matcher(trimmed).matches()) {
            // 录音文件在资源模块，不能拼到 smart-aster 的上下文下；前端用 /api 代理转发
            recording.setUrl("/smart-resource/file/url/" + trimmed);
        }
        return recording;
    }

    @Override
    public CdrStatsVO stats(String date) {
        LocalDate day = parseDate(date);
        Date start = toDate(day.atStartOfDay());
        Date end = toDate(day.plusDays(1).atStartOfDay());

        Map<String, Object> row = cdrDao.stats(start, end);
        CdrStatsVO stats = new CdrStatsVO();
        stats.setDate(day.toString());
        if (row == null || row.isEmpty()) {
            return stats;
        }
        stats.setTotalCalls(toLong(row.get("total")));
        stats.setAnsweredCalls(toLong(row.get("answered")));
        stats.setInboundCalls(toLong(row.get("inbound")));
        stats.setOutboundCalls(toLong(row.get("outbound")));
        stats.setInnerCalls(toLong(row.get("inner_call")));
        stats.setAiCalls(toLong(row.get("ai")));
        stats.setTransferCalls(toLong(row.get("transferred")));
        stats.setAvgDurationSeconds(Math.max(0, toLong(row.get("avg_duration"))));
        stats.setAnswerRate(percent(stats.getAnsweredCalls(), stats.getTotalCalls()));
        stats.setAiRate(percent(stats.getAiCalls(), stats.getAnsweredCalls()));
        return stats;
    }

    private CallInfoDO requireCall(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "通话记录ID不能为空");
        CallInfoDO call = cdrDao.getCall(id);
        JpowerAssert.notNull(call, JpowerError.Business, "通话记录不存在");
        return call;
    }

    private LocalDate parseDate(String date) {
        if (Fc.isBlank(date)) {
            return LocalDate.now();
        }
        try {
            LocalDate day = LocalDate.parse(date.trim());
            JpowerAssert.isTrue(!day.isBefore(MIN_DATE) && !day.isAfter(MAX_DATE), JpowerError.Business,
                    "统计日期超出范围");
            return day;
        } catch (DateTimeParseException e) {
            JpowerAssert.isTrue(false, JpowerError.Business, "统计日期格式应为 yyyy-MM-dd");
            return null;
        }
    }

    /**
     * 支持日期、日期+时分、日期+时分秒，以及 ISO 的 T 分隔写法。只传日期时，开始取当天 0 点，结束取当天 23:59:59。
     */
    private Date parseDateTime(String value, boolean endOfDay) {
        if (Fc.isBlank(value)) {
            return null;
        }
        String text = value.trim().replace('T', ' ');
        try {
            LocalDateTime dateTime;
            if (text.length() == 10) {
                LocalDate day = LocalDate.parse(text);
                dateTime = endOfDay ? day.atTime(23, 59, 59) : day.atStartOfDay();
            } else if (text.length() == 16) {
                dateTime = LocalDateTime.parse(text, MINUTE_TIME);
            } else {
                dateTime = LocalDateTime.parse(text, DATE_TIME);
            }
            return toDate(dateTime);
        } catch (DateTimeParseException e) {
            JpowerAssert.isTrue(false, JpowerError.Business,
                    "时间格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
            return null;
        }
    }

    private Date toDate(LocalDateTime dateTime) {
        return Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    }

    private void checkType(Integer type) {
        JpowerAssert.isTrue(Fc.isNull(type) || type >= 1 && type <= 3, JpowerError.Business,
                "呼叫类型只能是 1、2、3");
    }

    private void checkOutType(Integer outType) {
        JpowerAssert.isTrue(Fc.isNull(outType) || outType == 10 || outType == 21 || outType == 22,
                JpowerError.Business, "呼出类型只能是 10、21、22");
    }

    private void checkState(Integer state) {
        JpowerAssert.isTrue(Fc.isNull(state) || switch (state) {
            case 0, 1, 2, 3, 10, 101, 102 -> true;
            default -> false;
        }, JpowerError.Business, "通话状态取值不合法");
    }

    private void checkHangupState(Integer hangupState) {
        JpowerAssert.isTrue(Fc.isNull(hangupState) || switch (hangupState) {
            case 1000, 1001, 1002, 1017, 1018, 1021, 9998, 9999, 9990 -> true;
            default -> false;
        }, JpowerError.Business, "挂断状态取值不合法");
    }

    private String trimToNull(String value) {
        return Fc.isBlank(value) ? null : value.trim();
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
