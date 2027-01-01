package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.budget.mapper.RealtimeUsageMapper;
import com.itxinfei.callcenter.aster.dbs.dao.agent.CallAgentDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CdrDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.CallModelDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.AiShareVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CallInfoVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDimensionStatVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrHalfHourStatVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrHourlyStatVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrMessageVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingContentVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.SeatWorktimeVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.TransferVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.aster.service.ICallCdrService;
import com.itxinfei.callcenter.aster.service.ICdrExportAuditService;
import com.itxinfei.callcenter.aster.service.support.FunctionCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import com.itxinfei.callcenter.platform.constants.ImportExportConstants;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 通话记录查询实现。只读，数据由呼叫链路写入。
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CallCdrServiceImpl implements ICallCdrService {

    private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);
    private static final Pattern NUMERIC_ID = Pattern.compile("\\d+");
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter MINUTE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** 报表最多返回的维度行数，坐席/线路/队列通常远小于这个量 */
    private static final int MAX_REPORT_ROWS = 200;
    /**
     * 单次导出行数上限，默认与 {@link ImportExportConstants#MAX_EXPORT_ROWS} 对齐（20000 行，约 6MB），
     * 保持现场可通过 itxinfei-callcenter.cdr.export-max-rows 调低或调高的能力；调高时注意服务端 CSV 拼接的内存占用
     */
    @Value("${itxinfei-callcenter.cdr.export-max-rows:20000}")
    private int maxExportRows = ImportExportConstants.MAX_EXPORT_ROWS;

    private final CdrDao cdrDao;
    private final CallAgentDao callAgentDao;
    private final CallModelDao callModelDao;
    private final RealtimeUsageMapper realtimeUsageMapper;
    private final CallSeatScheduleDao callSeatScheduleDao;
    private final ICdrExportAuditService cdrExportAuditService;
    /** 按钮级功能码判定（cdr:phone:plain / cdr:export），见 FunctionCodes */
    private final FunctionCodes functionCodes;

    /** 文件服务客户端：录音字节经资源模块取，调用方必须先做归属校验（批 80） */
    private final FileClient fileClient;

    @Override
    public Pg<CallInfoVO> page(CdrQueryVO query) {
        prepare(query);
        Date start = parseDateTime(query.getBeginTime(), false);
        Date end = parseDateTime(query.getEndTime(), true);
        CallcenterAssert.isTrue(start == null || end == null || start.before(end), CallcenterError.Business,
                "结束时间必须晚于开始时间");
        Pg<CallInfoDO> pg = cdrDao.page(query, start, end);
        // 号码默认掩码；只有持 cdr:phone:plain 功能码的账号才看到完整号（超管同口径）
        boolean plain = functionCodes.canPlainPhone();
        return Pg.of(pg.getTotal(), pg.getList().stream().map(row -> toInfoVO(row, plain)).toList());
    }

    @Override
    public CdrDetailVO detail(Long id) {
        CallInfoDO call = requireCall(id);
        CdrDetailVO detail = new CdrDetailVO();
        BeanUtils.copyProperties(call, detail);
        // 与分页同一口径：详情不因为字段更全就默认给明文
        detail.setPhone(PhoneMasker.maskUnless(call.getPhone(), functionCodes.canPlainPhone()));
        List<CallInfoDetailDO> messages = cdrDao.listMessages(id);
        detail.setMessages(messages.stream().map(this::toMessageVO).toList());
        detail.setTransfers(cdrDao.listTransfers(id).stream().map(this::toTransferVO).toList());
        fillAiInsight(detail, call, messages);
        return detail;
    }

    /**
     * 给详情补 AI 通话技术指标：智能体、模型、音色、对话轮次、当日额度用量。
     * <p>
     * 全部来自既有表，不额外采集；任何一步查不到都只留空，不能让详情接口报错。
     */
    private void fillAiInsight(CdrDetailVO detail, CallInfoDO call, List<CallInfoDetailDO> messages) {
        detail.setMessageCount(messages == null ? 0 : messages.size());
        if (messages != null && !messages.isEmpty()) {
            int user = 0;
            int bot = 0;
            for (CallInfoDetailDO message : messages) {
                if (!Fc.equalsValue(message.getType(), CallMessageTypeEnum.USER.toValue())) {
                    bot++;
                } else {
                    user++;
                }
            }
            detail.setUserMessageCount(user);
            detail.setBotMessageCount(bot);
        }
        Long agentId = call.getIvrId();
        if (Fc.isNull(agentId)) {
            // 非智能体通话（纯 IVR / 人工），没有模型与音色可填
            return;
        }
        try {
            AgentDO agent = callAgentDao.getById(agentId);
            if (agent == null) {
                return;
            }
            detail.setAgentName(agent.getName());
            detail.setVoice(agent.getVoice());
            if (Fc.notNull(agent.getModelId())) {
                ModelDO model = callModelDao.getById(agent.getModelId());
                if (model != null) {
                    detail.setModelName(model.getName());
                    detail.setModelProtocol(model.getProtocol());
                }
            }
            LocalDate usageDay = call.getCallTime() == null
                    ? LocalDate.now()
                    : call.getCallTime().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            String day = usageDay.toString();
            detail.setUsageDate(day);
            detail.setUsageSecondsToday(realtimeUsageMapper.findSeconds(agentId, day));
            detail.setUsageCallCountToday(realtimeUsageMapper.findCallCount(agentId, day));
            detail.setUsageCostToday(realtimeUsageMapper.findCost(agentId, day));
        } catch (Exception e) {
            log.warn("[Cdr] 组装 AI 通话指标失败，只返回基础字段==>>callId={}, error={}", call.getId(), e.getMessage());
        }
    }

    @Override
    public List<CdrMessageVO> messages(Long id) {
        requireCall(id);
        return cdrDao.listMessages(id).stream().map(this::toMessageVO).toList();
    }

    @Override
    public List<TransferVO> transfers(Long id) {
        requireCall(id);
        return cdrDao.listTransfers(id).stream().map(this::toTransferVO).toList();
    }

    /**
     * DO → 通话记录 VO：只带页面字段，基类内部字段（tenantCode/createOrg/createUser/
     * updateUser/updateTime/params）不出网；字段类型与注解照抄 DO，序列化形态不变。
     */
    private CallInfoVO toInfoVO(CallInfoDO row, boolean plain) {
        if (row == null) {
            return null;
        }
        CallInfoVO vo = new CallInfoVO();
        BeanUtils.copyProperties(row, vo);
        // 号码按权限决定掩码/明文；查询条件里的 phone 是筛选值，不回显
        vo.setPhone(PhoneMasker.maskUnless(row.getPhone(), plain));
        return vo;
    }

    /** DO → 对话明细 VO */
    private CdrMessageVO toMessageVO(CallInfoDetailDO row) {
        if (row == null) {
            return null;
        }
        CdrMessageVO vo = new CdrMessageVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    /** DO → 转接链路 VO */
    private TransferVO toTransferVO(CallTransferInfoDO row) {
        if (row == null) {
            return null;
        }
        TransferVO vo = new TransferVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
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
        // 批 80：不再把明文 fileId 拼进文件服务的密文端点——既跨租户越权，也根本取不到（/file/url/{base} 只收 DES 密文）
        // 播放/下载统一走 GET /cdr/{id}/recording/content，由服务端按 callId 取字节
        return recording;
    }

    @Override
    public CdrRecordingContentVO recordingContent(Long id) {
        CallInfoDO call = requireCall(id);
        String fileId = call.getFileId();
        // 本地 Asterisk 路径、未上传的一律不代管：本方法只代理对象存储里的录音
        if (Fc.isBlank(fileId) || !NUMERIC_ID.matcher(fileId.trim()).matches()) {
            return null;
        }
        Long fid;
        try {
            fid = Long.valueOf(fileId.trim());
        } catch (NumberFormatException e) {
            log.warn("[Cdr] 录音文件标识非法，跳过取字节==>>callId={}, fileId={}", id, fileId);
            return null;
        }
        R<FileDTO> r = fileClient.getFileDetail(fid);
        if (r == null || !r.isStatus() || r.getData() == null
                || r.getData().getContent() == null || r.getData().getContent().length == 0) {
            log.warn("[Cdr] 录音字节为空==>>callId={}, fileId={}", id, fid);
            return null;
        }
        FileDTO file = r.getData();
        CdrRecordingContentVO vo = new CdrRecordingContentVO();
        vo.setName(file.getName());
        vo.setContentType(contentTypeOf(file.getFileType(), file.getPath()));
        vo.setData(file.getContent());
        return vo;
    }

    /** 按文件类型/路径后缀推断 MIME；推断不出用 octet-stream，不返回 null 让浏览器猜 */
    private String contentTypeOf(String fileType, String path) {
        String source = Fc.isBlank(fileType) ? (path == null ? "" : path) : fileType;
        String lower = source.toLowerCase();
        int dot = lower.indexOf('.');
        String ext = dot >= 0 ? lower.substring(dot + 1) : lower;
        switch (ext) {
            case "wav":
                return "audio/wav";
            case "mp3":
                return "audio/mpeg";
            case "ogg":
            case "oga":
                return "audio/ogg";
            case "m4a":
                return "audio/mp4";
            default:
                return "application/octet-stream";
        }
    }

    @Override
    public CdrStatsVO stats(String date) {
        LocalDate day = parseDate(date);
        Date start = toDate(day.atStartOfDay());
        Date end = toDate(day.plusDays(1).atStartOfDay());

        Map<String, Object> row = cdrDao.stats(start, end);
        CdrStatsVO stats = new CdrStatsVO();
        stats.setDate(day.toString());
        // 分布独立查一次：DB 只返回有通话的桶，这里补满，前端不用自己补 0
        stats.setHourly(hourlyStats(start, end));
        stats.setHalfHourly(halfHourStats(start, end));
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
        // 转人工占比与 AI 完成率同分母（已接听），两者合计不含未接听部分
        stats.setTransferRate(percent(stats.getTransferCalls(), stats.getAnsweredCalls()));
        return stats;
    }

    @Override
    public AiShareVO aiShare(String begin, String end) {
        LocalDate day = parseDate(begin);
        LocalDate last = Fc.isBlank(end) ? day : parseDate(end);
        CallcenterAssert.isTrue(!last.isBefore(day), CallcenterError.Business, "结束日期不能早于开始日期");
        Date start = toDate(day.atStartOfDay());
        Date finish = toDate(last.plusDays(1).atStartOfDay());

        AiShareVO share = new AiShareVO();
        share.setBegin(day.toString());
        share.setEnd(last.toString());
        Map<String, Object> row = cdrDao.aiShare(start, finish);
        if (row == null || row.isEmpty()) {
            return share;
        }
        long answered = toLong(row.get("answered"));
        long ai = toLong(row.get("ai"));
        long transferred = toLong(row.get("transferred"));
        // 转人工可能含未接听的转接尝试，兜住负数，保证三桶非负且合计等于已接听
        long other = Math.max(0L, answered - ai - transferred);
        share.setTotalCalls(toLong(row.get("total")));
        share.setAnsweredCalls(answered);
        share.setAiCalls(ai);
        share.setTransferCalls(transferred);
        share.setOtherCalls(other);
        share.setAiRate(percent(ai, answered));
        share.setTransferRate(percent(transferred, answered));
        share.setOtherRate(percent(other, answered));
        return share;
    }

    /**
     * 坐席工时：实际（状态流水聚合）叠加计划（排班按区间裁剪）。
     *
     * <p>计划来自 call_seat_schedule + call_shift：有排班但整段没上线的坐席会补成「缺勤行」
     * （在线时长为 0），这样「排了班没出勤」不会在报表里隐身。整天没排班也没上线的坐席仍不出现。</p>
     */
    @Override
    public List<SeatWorktimeVO> seatWorktime(String begin, String end) {
        LocalDate day = parseDate(begin);
        LocalDate last = Fc.isBlank(end) ? day : parseDate(end);
        CallcenterAssert.isTrue(!last.isBefore(day), CallcenterError.Business, "结束日期不能早于开始日期");
        LocalDateTime start = day.atStartOfDay();
        LocalDateTime finish = last.plusDays(1).atStartOfDay();
        Map<Long, SeatWorktimeVO> bySeat = new LinkedHashMap<>();
        List<Map<String, Object>> rows = cdrDao.seatWorktime(start, finish);
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                SeatWorktimeVO item = toWorktime(row);
                bySeat.put(item.getSeatId(), item);
            }
        }
        Map<Long, Long> planSeconds = new HashMap<>();
        Map<Long, SeatSchedulePageVO> planMeta = new HashMap<>();
        for (SeatSchedulePageVO slot : callSeatScheduleDao.listPlanSlots(day, last)) {
            long overlap = overlapSeconds(slot, start, finish);
            // 完全落在区间外的槽（如被裁掉的跨天尾部）不计，避免误判缺勤
            if (overlap > 0) {
                planSeconds.merge(slot.getSeatId(), overlap, Long::sum);
                planMeta.putIfAbsent(slot.getSeatId(), slot);
            }
        }
        for (Long seatId : planSeconds.keySet()) {
            bySeat.computeIfAbsent(seatId, id -> absentRow(planMeta.get(id)));
        }
        for (SeatWorktimeVO item : bySeat.values()) {
            long plan = planSeconds.getOrDefault(item.getSeatId(), 0L);
            item.setPlanSeconds(plan);
            item.setDiffSeconds(item.getOnlineSeconds() - plan);
            item.setCompletionRate(percent(item.getOnlineSeconds(), plan));
        }
        return bySeat.values().stream()
                .sorted(Comparator.comparingLong(SeatWorktimeVO::getOnlineSeconds).reversed()
                        .thenComparing(Comparator.comparingLong(SeatWorktimeVO::getPlanSeconds).reversed()))
                .toList();
    }

    private SeatWorktimeVO toWorktime(Map<String, Object> row) {
        SeatWorktimeVO item = new SeatWorktimeVO();
        item.setSeatId(toLong(row.get("seat_id")));
        item.setSeatNo(row.get("seat_no") == null ? "" : String.valueOf(row.get("seat_no")));
        item.setName(row.get("name") == null ? "" : String.valueOf(row.get("name")));
        item.setExtension(row.get("extension") == null ? "" : String.valueOf(row.get("extension")));
        long online = toLong(row.get("online_seconds"));
        long talk = toLong(row.get("talk_seconds"));
        long busy = toLong(row.get("busy_seconds"));
        item.setOnlineSeconds(online);
        item.setTalkSeconds(talk);
        item.setBusySeconds(busy);
        item.setIdleSeconds(Math.max(0L, online - talk - busy));
        // 占用率 =（通话 + 示忙）/ 在线，与 AI 占比同分母口径一致，保留两位
        item.setOccupancyRate(percent(talk + busy, online));
        return item;
    }

    /** 有排班但区间内没有任何在线记录：补一行缺勤，在线/通话/示忙/空闲全 0、占用率 0 */
    private SeatWorktimeVO absentRow(SeatSchedulePageVO slot) {
        SeatWorktimeVO item = new SeatWorktimeVO();
        item.setSeatId(slot.getSeatId());
        item.setSeatNo(Fc.isBlank(slot.getSeatNo()) ? "" : slot.getSeatNo());
        item.setName(Fc.isBlank(slot.getSeatName()) ? "" : slot.getSeatName());
        item.setExtension(Fc.isBlank(slot.getExtension()) ? "" : slot.getExtension());
        return item;
    }

    /**
     * 班次段与统计区间的交集秒数；结束时间早于或等于开始时间视为次日结束（跨天班）。
     * 时段缺失或解析失败按 0 计，不让个别脏数据炸掉整张报表。
     */
    private long overlapSeconds(SeatSchedulePageVO slot, LocalDateTime start, LocalDateTime finish) {
        if (slot.getWorkDate() == null || Fc.isBlank(slot.getStartTime()) || Fc.isBlank(slot.getEndTime())) {
            return 0L;
        }
        LocalTime from = parseShiftTime(slot.getStartTime());
        LocalTime to = parseShiftTime(slot.getEndTime());
        if (from == null || to == null) {
            return 0L;
        }
        LocalDate date = slot.getWorkDate();
        LocalDateTime segStart = date.atTime(from);
        LocalDateTime segEnd = !to.isAfter(from) ? date.plusDays(1).atTime(to) : date.atTime(to);
        LocalDateTime lo = segStart.isBefore(start) ? start : segStart;
        LocalDateTime hi = segEnd.isAfter(finish) ? finish : segEnd;
        return hi.isAfter(lo) ? Duration.between(lo, hi).getSeconds() : 0L;
    }

    private LocalTime parseShiftTime(String value) {
        try {
            return LocalTime.parse(value.trim());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 今日 24 小时通话分布：DB 侧按 HOUR(call_time) 聚合，只返回有通话的小时，
     * 这里按 0—23 顺序补满，保证前端拿到的永远是 24 条（没通话的小时 total 为 0）。
     */
    private List<CdrHourlyStatVO> hourlyStats(Date start, Date end) {
        List<CdrHourlyStatVO> hourly = new ArrayList<>(24);
        for (int hour = 0; hour < 24; hour++) {
            hourly.add(new CdrHourlyStatVO(hour));
        }
        List<Map<String, Object>> rows = cdrDao.hourly(start, end);
        if (rows == null || rows.isEmpty()) {
            return hourly;
        }
        for (Map<String, Object> row : rows) {
            long hour = toLong(row.get("h"));
            if (hour < 0 || hour > 23) {
                continue;
            }
            long total = toLong(row.get("total"));
            long answered = toLong(row.get("answered"));
            CdrHourlyStatVO bucket = hourly.get((int) hour);
            bucket.setTotal(total);
            bucket.setAnswered(answered);
            bucket.setMissed(Math.max(0, total - answered));
        }
        return hourly;
    }

    /**
     * 今日 48 个半小时通话分布：DB 侧按 slot（小时×2+分钟/30）聚合，只返回有通话的桶，
     * 这里按 0—47 顺序补满，保证前端拿到的永远是 48 条。
     */
    private List<CdrHalfHourStatVO> halfHourStats(Date start, Date end) {
        List<CdrHalfHourStatVO> buckets = new ArrayList<>(48);
        for (int slot = 0; slot < 48; slot++) {
            buckets.add(new CdrHalfHourStatVO(slot));
        }
        List<Map<String, Object>> rows = cdrDao.halfHourly(start, end);
        if (rows == null || rows.isEmpty()) {
            return buckets;
        }
        for (Map<String, Object> row : rows) {
            long slot = toLong(row.get("slot"));
            if (slot < 0 || slot > 47) {
                continue;
            }
            long total = toLong(row.get("total"));
            long answered = toLong(row.get("answered"));
            CdrHalfHourStatVO bucket = buckets.get((int) slot);
            bucket.setTotal(total);
            bucket.setAnswered(answered);
            bucket.setMissed(Math.max(0, total - answered));
        }
        return buckets;
    }

    @Override
    public List<CdrDimensionStatVO> report(String dimension, CdrQueryVO query) {
        prepare(query);
        String dim = Fc.isBlank(dimension) ? "seat" : dimension.trim().toLowerCase();
        CallcenterAssert.isTrue("seat".equals(dim) || "line".equals(dim) || "queue".equals(dim), CallcenterError.Business,
                "报表维度只支持 seat（坐席）、line（线路）或 queue（队列）");

        Date start = parseDateTime(query.getBeginTime(), false);
        Date end = parseDateTime(query.getEndTime(), true);
        CallcenterAssert.isTrue(start == null || end == null || start.before(end), CallcenterError.Business,
                "结束时间必须晚于开始时间");

        List<Map<String, Object>> rows;
        if ("queue".equals(dim)) {
            rows = cdrDao.queueReport(start, end, MAX_REPORT_ROWS);
        } else {
            rows = "seat".equals(dim)
                    ? cdrDao.seatReport(start, end, MAX_REPORT_ROWS)
                    : cdrDao.lineReport(start, end, MAX_REPORT_ROWS);
        }

        List<CdrDimensionStatVO> result = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            CdrDimensionStatVO vo = new CdrDimensionStatVO();
            vo.setKey(row.get("dim_key") == null ? "" : String.valueOf(row.get("dim_key")));
            vo.setTotal(toLong(row.get("total")));
            vo.setAnswered(toLong(row.get("answered")));
            vo.setMissed(toLong(row.get("missed")));
            vo.setInbound(toLong(row.get("inbound")));
            vo.setOutbound(toLong(row.get("outbound")));
            vo.setTransferred(toLong(row.get("transferred")));
            vo.setTalkSeconds(toLong(row.get("talk_seconds")));
            vo.setAvgSeconds(Math.max(0, toLong(row.get("avg_seconds"))));
            vo.setAnswerRate(percent(vo.getAnswered(), vo.getTotal()));
            result.add(vo);
        }
        fillTalkShare(result);
        return result;
    }

    /**
     * 坐席负荷占比：各维度通话秒数 / 本次全部维度合计。
     * <p>没有坐席签入/示忙流水，算不出标准 occupancy（通话+话后 / 签入时长），
     * 这里只给可解释的时长占比；合计为 0 时全部留空，避免出现 0% 的假口径。</p>
     */
    private void fillTalkShare(List<CdrDimensionStatVO> rows) {
        long sum = 0L;
        for (CdrDimensionStatVO row : rows) {
            sum += row.getTalkSeconds() == null ? 0L : row.getTalkSeconds();
        }
        if (sum <= 0) {
            return;
        }
        for (CdrDimensionStatVO row : rows) {
            row.setTalkShare(percent(row.getTalkSeconds() == null ? 0L : row.getTalkSeconds(), sum));
        }
    }

    @Override
    public byte[] exportCsv(CdrQueryVO query) {
        prepare(query);
        Date start = parseDateTime(query.getBeginTime(), false);
        Date end = parseDateTime(query.getEndTime(), true);
        CallcenterAssert.isTrue(start == null || end == null || start.before(end), CallcenterError.Business,
                "结束时间必须晚于开始时间");

        long total = cdrDao.countForExport(query, start, end);
        // 上限与文案全仓统一（用户/监控/CDR 同一口径，见 ImportExportConstants）
        CallcenterAssert.isTrue(total <= maxExportRows, CallcenterError.Business,
                ImportExportConstants.exceedMessage());

        // 导出权限：URL 鉴权（网关按功能菜单拦截）之外的服务层双保险，没码直接拒
        CallcenterAssert.isTrue(functionCodes.canExport(), CallcenterError.Auth, "没有通话记录导出权限");
        List<CallInfoDO> rows = cdrDao.listForExport(query, start, end, maxExportRows);
        // 号码默认脱敏（口径同坐席侧 PhoneMasker）；要出完整号码需同时满足两个条件：
        // 调用方显式传 mask=false，且当前账号持 cdr:phone:plain 功能码（超管同口径）。
        boolean requestedPlain = Boolean.FALSE.equals(query.getMask());
        boolean plain = requestedPlain && functionCodes.canPlainPhone();
        if (requestedPlain && !plain) {
            log.info("[CDR] 请求导出明文号码但当前账号无明文权限，按脱敏导出：user={}, rows={}",
                    ShieldUtil.getUserName(), rows.size());
        }
        if (plain) {
            log.warn("[CDR] 导出明文号码：rows={}, type={}, outType={}, phone={}, extension={}, begin={}, end={}",
                    rows.size(), query.getType(), query.getOutType(),
                    PhoneMasker.mask(query.getPhone()), query.getExtension(),
                    query.getBeginTime(), query.getEndTime());
        }
        byte[] data = buildCsv(rows, plain);
        // 每一次导出都落审计（含脱敏导出）：谁、什么条件、多少行、是否明文，事后可追溯
        cdrExportAuditService.record(ShieldUtil.getUserId(), ShieldUtil.getUserName(),
                summarize(query), rows.size(), plain);
        return data;
    }

    /**
     * 导出条件摘要：写入审计表的查询条件，号码按掩码口径记录，避免摘要本身变成泄露渠道。
     */
    private String summarize(CdrQueryVO query) {
        StringBuilder sb = new StringBuilder(200);
        appendIfPresent(sb, "type", query.getType() == null ? null : String.valueOf(query.getType()));
        appendIfPresent(sb, "outType", query.getOutType() == null ? null : String.valueOf(query.getOutType()));
        appendIfPresent(sb, "phone", PhoneMasker.mask(query.getPhone()));
        appendIfPresent(sb, "extension", query.getExtension());
        appendIfPresent(sb, "channelLine", query.getChannelLine());
        appendIfPresent(sb, "state", query.getState() == null ? null : String.valueOf(query.getState()));
        appendIfPresent(sb, "begin", query.getBeginTime());
        appendIfPresent(sb, "end", query.getEndTime());
        return sb.length() == 0 ? "全部" : sb.toString();
    }

    private void appendIfPresent(StringBuilder sb, String name, String value) {
        if (Fc.isBlank(value)) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(' ');
        }
        sb.append(name).append('=').append(value);
    }

    private byte[] buildCsv(List<CallInfoDO> rows, boolean plain) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("拨打时间,响铃时间,接听时间,挂断时间,呼叫类型,呼出类型,号码,分机,中继线路,通话状态,挂断状态,挂断原因,挂断方,是否转人工,通话时长(秒),链路ID,流程\r\n");
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        for (CallInfoDO row : rows) {
            sb.append(csv(formatDate(row.getCallTime(), formatter))).append(',')
                    .append(csv(formatDate(row.getRingTime(), formatter))).append(',')
                    .append(csv(formatDate(row.getAnswerTime(), formatter))).append(',')
                    .append(csv(formatDate(row.getHangupTime(), formatter))).append(',')
                    .append(csv(typeName(row.getType()))).append(',')
                    .append(csv(outTypeName(row.getOutType()))).append(',')
                    .append(csv(plain ? row.getPhone() : PhoneMasker.mask(row.getPhone()))).append(',')
                    .append(csv(row.getExtension())).append(',')
                    .append(csv(row.getChannelLine())).append(',')
                    .append(csv(stateName(row.getState()))).append(',')
                    .append(csv(hangupStateName(row.getHangupState()))).append(',')
                    .append(csv(row.getHangupCause())).append(',')
                    .append(csv(row.getHangupUser())).append(',')
                    .append(csv(Boolean.TRUE.equals(row.getIsTransfer()) ? "是" : "否")).append(',')
                    .append(durationSeconds(row.getAnswerTime(), row.getHangupTime())).append(',')
                    .append(csv(row.getLinkedId())).append(',')
                    .append(csv(row.getContext())).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void prepare(CdrQueryVO query) {
        CallcenterAssert.notNull(query, CallcenterError.Business, "查询条件不能为空");
        checkType(query.getType());
        checkOutType(query.getOutType());
        checkState(query.getState());
        checkHangupState(query.getHangupState());
        query.setPhone(StrUtil.trimToNull(query.getPhone()));
        query.setExtension(StrUtil.trimToNull(query.getExtension()));
        query.setChannelLine(StrUtil.trimToNull(query.getChannelLine()));
        query.setLinkedId(StrUtil.trimToNull(query.getLinkedId()));
    }

    private String formatDate(Date value, SimpleDateFormat formatter) {
        return value == null ? "" : formatter.format(value);
    }

    private long durationSeconds(Date answerTime, Date hangupTime) {
        if (answerTime == null || hangupTime == null) {
            return 0L;
        }
        long seconds = (hangupTime.getTime() - answerTime.getTime()) / 1000L;
        return Math.max(0L, seconds);
    }

    /** CSV 统一加双引号转义，避免号码、挂断原因里出现逗号把列错开；同时中和 Excel 公式注入 */
    private static final String FORMULA_PREFIXES = "=+-@\t\r";

    private String csv(String value) {
        if (value == null) {
            return "\"\"";
        }
        String escaped = value.replace("\"", "\"\"");
        // 号码/挂断人/流程等字段以 = + - @ 或制表符开头时，表格软件会按公式执行（CSV 注入），加单引号前缀中和
        if (!escaped.isEmpty() && FORMULA_PREFIXES.indexOf(escaped.charAt(0)) >= 0) {
            escaped = "'" + escaped;
        }
        return "\"" + escaped + "\"";
    }

    private String typeName(CallTypeEnum type) {
        return type == null ? "" : type.getName();
    }

    private String outTypeName(CallOutTypeEnum outType) {
        return outType == null ? "" : outType.getName();
    }

    private String stateName(CallStateEnum state) {
        return state == null ? "" : state.getName();
    }

    private String hangupStateName(CallHangStateEnum state) {
        return state == null ? "" : state.getName();
    }

    private CallInfoDO requireCall(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "通话记录ID不能为空");
        CallInfoDO call = cdrDao.getCall(id);
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话记录不存在");
        return call;
    }

    private LocalDate parseDate(String date) {
        if (Fc.isBlank(date)) {
            return LocalDate.now();
        }
        try {
            LocalDate day = LocalDate.parse(date.trim());
            CallcenterAssert.isTrue(!day.isBefore(MIN_DATE) && !day.isAfter(MAX_DATE), CallcenterError.Business,
                    "统计日期超出范围");
            return day;
        } catch (DateTimeParseException e) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "统计日期格式应为 yyyy-MM-dd");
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
            CallcenterAssert.isTrue(false, CallcenterError.Business,
                    "时间格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
            return null;
        }
    }

    private Date toDate(LocalDateTime dateTime) {
        return Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    }

    private void checkType(Integer type) {
        CallcenterAssert.isTrue(Fc.isNull(type) || type >= 1 && type <= 3, CallcenterError.Business,
                "呼叫类型只能是 1、2、3");
    }

    private void checkOutType(Integer outType) {
        CallcenterAssert.isTrue(Fc.isNull(outType) || outType == 10 || outType == 21 || outType == 22,
                CallcenterError.Business, "呼出类型只能是 10、21、22");
    }

    private void checkState(Integer state) {
        CallcenterAssert.isTrue(Fc.isNull(state) || switch (state) {
            case 0, 1, 2, 3, 10, 101, 102 -> true;
            default -> false;
        }, CallcenterError.Business, "通话状态取值不合法");
    }

    private void checkHangupState(Integer hangupState) {
        CallcenterAssert.isTrue(Fc.isNull(hangupState) || switch (hangupState) {
            case 1000, 1001, 1002, 1017, 1018, 1021, 9998, 9999, 9990 -> true;
            default -> false;
        }, CallcenterError.Business, "挂断状态取值不合法");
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
