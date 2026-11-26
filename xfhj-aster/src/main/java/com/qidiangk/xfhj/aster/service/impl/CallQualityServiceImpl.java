package com.qidiangk.xfhj.aster.service.impl;

import cn.hutool.core.thread.ThreadUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.constants.CallMessageTypeEnum;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.CallModelDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.QualityInspectDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.QualitySettingDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.mapper.QualityInspectMapper;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.xfhj.aster.dbs.entity.model.ModelDO;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualityInspectDO;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualitySettingDO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualityInspectQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualitySummaryVO;
import com.qidiangk.xfhj.aster.realtime.cascaded.OpenAiChatClient;
import com.qidiangk.xfhj.aster.service.ICallQualityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.dbs.tenant.TenantBroker;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 录音质检 Service 实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallQualityServiceImpl extends BaseServiceImpl<QualityInspectMapper, QualityInspectDO>
        implements ICallQualityService {

    /** 每项满分，5 项合计 100 */
    private static final int ITEM_MAX = 20;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 自动质检内置评分要求；后台设置里填了 prompt 就用后台的 */
    private static final String DEFAULT_PROMPT = """
            你是呼叫中心质检员。根据下面这通电话的对话记录按五个维度打分，每项 0-20 分的整数：
            service 服务态度、business 业务准确、standard 沟通规范、emotion 情绪控制、record 信息记录。
            只输出一个 JSON 对象，不要任何解释、不要代码块标记，格式：
            {"service":18,"business":16,"standard":17,"emotion":19,"record":15,"comment":"一句话点评"}""";
    /** 设置没配置时的兜底署名 */
    private static final String DEFAULT_INSPECTOR = "AI质检";
    private static final String SOURCE_TEXT = "TEXT";
    private static final int DEFAULT_MIN_SECONDS = 10;
    /** 质检来源：人工 */
    private static final int SOURCE_MANUAL = 1;
    /** 质检来源：自动 */
    private static final int SOURCE_AUTO = 2;

    private final QualityInspectDao qualityInspectDao;
    private final CallInfoDao callInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    private final QualitySettingDao qualitySettingDao;
    private final CallModelDao callModelDao;
    private final ObjectMapper objectMapper;

    /** 文本大模型客户端按需创建：质检是低频动作，复用同一个 HttpClient 即可 */
    private volatile OpenAiChatClient chatClient;


    @Override
    public Pg<QualityInspectDO> page(QualityInspectQueryVO query) {
        return qualityInspectDao.page(query);
    }

    @Override
    public QualityInspectDO detail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "质检记录ID不能为空");
        QualityInspectDO inspect = getById(id);
        JpowerAssert.notNull(inspect, JpowerError.Business, "质检记录不存在");
        return inspect;
    }

    @Override
    public QualitySummaryVO summary(String beginTime, String endTime) {
        LocalDateTime start = parseTime(beginTime, false);
        LocalDateTime end = parseTime(endTime, true);
        JpowerAssert.isTrue(start == null || end == null || start.isBefore(end), JpowerError.Business,
                "结束时间必须晚于开始时间");

        List<QualityInspectDO> rows = list(Wrappers.getQueryWrapper()
                .ge(QualityInspectDO::getCreateTime, start, !Fc.isNull(start))
                .le(QualityInspectDO::getCreateTime, end, !Fc.isNull(end))
                .orderBy(QualityInspectDO::getCreateTime, false));

        QualitySummaryVO summary = new QualitySummaryVO();
        summary.setTotal(rows.size());
        if (rows.isEmpty()) {
            return summary;
        }

        long excellent = 0;
        long qualified = 0;
        long improve = 0;
        double scoreSum = 0;
        double serviceSum = 0;
        double businessSum = 0;
        double standardSum = 0;
        double emotionSum = 0;
        double recordSum = 0;
        Map<String, QualitySummaryVO.InspectorRow> inspectorRows = new LinkedHashMap<>();

        for (QualityInspectDO row : rows) {
            int total = Fc.isNull(row.getTotalScore()) ? 0 : row.getTotalScore();
            int level = Fc.isNull(row.getLevel()) ? 3 : row.getLevel();
            if (level == 1) {
                excellent++;
            } else if (level == 2) {
                qualified++;
            } else {
                improve++;
            }
            scoreSum += total;
            serviceSum += Fc.isNull(row.getScoreService()) ? 0 : row.getScoreService();
            businessSum += Fc.isNull(row.getScoreBusiness()) ? 0 : row.getScoreBusiness();
            standardSum += Fc.isNull(row.getScoreStandard()) ? 0 : row.getScoreStandard();
            emotionSum += Fc.isNull(row.getScoreEmotion()) ? 0 : row.getScoreEmotion();
            recordSum += Fc.isNull(row.getScoreRecord()) ? 0 : row.getScoreRecord();

            String inspector = Fc.isBlank(row.getInspector()) ? "(未署名)" : row.getInspector().trim();
            QualitySummaryVO.InspectorRow item = inspectorRows.computeIfAbsent(inspector,
                    QualitySummaryVO.InspectorRow::new);
            item.setTotal(item.getTotal() + 1);
            item.setAvgScore(addAvg(item.getAvgScore(), item.getTotal(), total));
            if (level == 1) {
                item.setExcellent(item.getExcellent() + 1);
            }
        }

        int count = rows.size();
        summary.setExcellent(excellent);
        summary.setQualified(qualified);
        summary.setImprove(improve);
        summary.setAvgScore(round1(scoreSum / count));
        summary.setAvgService(round1(serviceSum / count));
        summary.setAvgBusiness(round1(businessSum / count));
        summary.setAvgStandard(round1(standardSum / count));
        summary.setAvgEmotion(round1(emotionSum / count));
        summary.setAvgRecord(round1(recordSum / count));

        List<QualitySummaryVO.InspectorRow> inspectors = new ArrayList<>(inspectorRows.values());
        inspectors.sort(Comparator.comparingLong(QualitySummaryVO.InspectorRow::getTotal).reversed()
                .thenComparing(QualitySummaryVO.InspectorRow::getInspector));
        inspectors.forEach(item -> item.setAvgScore(round1(item.getAvgScore())));
        summary.setInspectors(inspectors);
        return summary;
    }

    /** 新增一条均值：滚动平均，避免每行都维护累加字段 */
    private double addAvg(double currentAvg, long newCount, int value) {
        return currentAvg + (value - currentAvg) / newCount;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /** 支持 yyyy-MM-dd 与 yyyy-MM-dd HH:mm:ss 两种入参；结束时间只给日期时补到当天最后一刻 */
    private LocalDateTime parseTime(String value, boolean endOfDay) {
        if (Fc.isBlank(value)) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                LocalDate date = LocalDate.parse(text, DATE_FORMAT);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            return LocalDateTime.parse(text, DATETIME_FORMAT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("时间格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss：" + value);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(QualityInspectDO inspect) {
        inspect.setId(null);
        inspect.setSource(Fc.isNull(inspect.getSource()) ? SOURCE_MANUAL : inspect.getSource());
        fillFromCall(inspect);
        computeScore(inspect);
        checkCallUnique(inspect.getCallId(), null);
        return qualityInspectDao.save(inspect);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(QualityInspectDO inspect) {
        JpowerAssert.notNull(inspect.getId(), JpowerError.Business, "质检记录ID不能为空");
        JpowerAssert.notNull(getById(inspect.getId()), JpowerError.Business, "质检记录不存在");
        fillFromCall(inspect);
        computeScore(inspect);
        checkCallUnique(inspect.getCallId(), inspect.getId());
        inspect.setInspector(Fc.isBlank(inspect.getInspector()) ? null : inspect.getInspector().trim());
        inspect.setComment(Fc.isBlank(inspect.getComment()) ? null : inspect.getComment().trim());
        return qualityInspectDao.updateById(inspect);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "质检记录不存在");
        return qualityInspectDao.removeById(id);
    }

    /** 通话必须存在，并把号码、分机、通话时间、录音 ID 冗余到质检记录上，列表不必再回表 */
    private void fillFromCall(QualityInspectDO inspect) {
        JpowerAssert.notNull(inspect.getCallId(), JpowerError.Business, "通话记录ID不能为空");
        CallInfoDO call = callInfoDao.getById(inspect.getCallId());
        JpowerAssert.notNull(call, JpowerError.Business, "通话记录不存在：" + inspect.getCallId());
        inspect.setPhone(call.getPhone());
        inspect.setExtension(call.getExtension());
        inspect.setCallTime(toLocalDateTime(call.getCallTime()));
        inspect.setFileId(call.getFileId());
        inspect.setInspector(Fc.isBlank(inspect.getInspector()) ? null : inspect.getInspector().trim());
        inspect.setComment(Fc.isBlank(inspect.getComment()) ? null : inspect.getComment().trim());
    }

    /** call_info 的时间列是 java.util.Date，质检表按 LocalDateTime 存，统一转一次 */
    private LocalDateTime toLocalDateTime(Date value) {
        return value == null ? null : LocalDateTime.ofInstant(value.toInstant(), ZoneId.systemDefault());
    }

    /** 五项各 0-20，总分求和，等级按总分分档 */
    private void computeScore(QualityInspectDO inspect) {
        int service = score(inspect.getScoreService(), "服务态度");
        int business = score(inspect.getScoreBusiness(), "业务准确");
        int standard = score(inspect.getScoreStandard(), "沟通规范");
        int emotion = score(inspect.getScoreEmotion(), "情绪控制");
        int record = score(inspect.getScoreRecord(), "信息记录");
        int total = service + business + standard + emotion + record;
        inspect.setTotalScore(total);
        inspect.setLevel(total >= 90 ? 1 : (total >= 70 ? 2 : 3));
    }

    private int score(Integer value, String label) {
        JpowerAssert.notNull(value, JpowerError.Business, "请完成「" + label + "」打分");
        JpowerAssert.isTrue(value >= 0 && value <= ITEM_MAX, JpowerError.Business,
                "「" + label + "」得分需在 0-" + ITEM_MAX + " 之间");
        return value;
    }

    /** 一条通话只保留一条有效质检记录，避免同一通电话重复打分 */
    private void checkCallUnique(Long callId, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().eq(QualityInspectDO::getCallId, callId);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(QualityInspectDO::getId, excludeId);
        }
        JpowerAssert.isTrue(qualityInspectDao.list(wrapper).isEmpty(), JpowerError.Business,
                "该通话已存在质检记录，请直接编辑原记录");
    }

    // ─────────────────────────── 自动质检 ───────────────────────────

    @Override
    public QualitySettingDO getSetting() {
        QualitySettingDO setting = qualitySettingDao.getCurrent();
        if (setting == null) {
            return defaultSetting();
        }
        // 存量行字段可能为空，读取时补齐，前端表单不用处理 null
        setting.setEnabled(Fc.isNull(setting.getEnabled()) ? 0 : setting.getEnabled());
        setting.setSource(Fc.isBlank(setting.getSource()) ? SOURCE_TEXT : setting.getSource());
        setting.setInspector(Fc.isBlank(setting.getInspector()) ? DEFAULT_INSPECTOR : setting.getInspector());
        setting.setMinSeconds(Fc.isNull(setting.getMinSeconds()) ? DEFAULT_MIN_SECONDS : setting.getMinSeconds());
        return setting;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveSetting(QualitySettingDO setting) {
        JpowerAssert.notNull(setting, JpowerError.Business, "质检设置不能为空");
        if (Fc.notNull(setting.getModelId())) {
            JpowerAssert.notNull(callModelDao.getById(setting.getModelId()), JpowerError.Business,
                    "质检模型不存在：" + setting.getModelId());
        }
        setting.setEnabled(Fc.notNull(setting.getEnabled()) && setting.getEnabled() == 1 ? 1 : 0);
        setting.setSource(Fc.isBlank(setting.getSource()) ? SOURCE_TEXT : setting.getSource().trim().toUpperCase());
        setting.setInspector(Fc.isBlank(setting.getInspector()) ? DEFAULT_INSPECTOR : setting.getInspector().trim());
        setting.setMinSeconds(Fc.isNull(setting.getMinSeconds()) || setting.getMinSeconds() < 0
                ? DEFAULT_MIN_SECONDS : setting.getMinSeconds());

        QualitySettingDO current = qualitySettingDao.getCurrent();
        if (current != null) {
            setting.setId(current.getId());
            return qualitySettingDao.updateById(setting);
        }
        setting.setId(null);
        return qualitySettingDao.save(setting);
    }

    @Override
    public QualityInspectDO autoInspect(Long callId) {
        JpowerAssert.notNull(callId, JpowerError.Business, "通话记录ID不能为空");
        QualitySettingDO setting = getSetting();
        JpowerAssert.notNull(setting.getModelId(), JpowerError.Business,
                "还没有配置质检模型，请先在「质检设置」里选择用于质检的模型");
        ModelDO model = callModelDao.getById(setting.getModelId());
        JpowerAssert.notNull(model, JpowerError.Business, "质检模型不存在：" + setting.getModelId());
        JpowerAssert.isTrue(Fc.isNotBlank(model.getUrl()) && Fc.isNotBlank(model.getModel()),
                JpowerError.Business, "质检模型的地址或模型名未填完整：" + model.getName());
        CallInfoDO call = callInfoDao.getById(callId);
        JpowerAssert.notNull(call, JpowerError.Business, "通话记录不存在：" + callId);
        JpowerAssert.isTrue(!existsInspect(callId), JpowerError.Business,
                "该通话已存在质检记录，请直接编辑原记录");
        String dialog = dialogText(callId);
        JpowerAssert.isTrue(Fc.isNotBlank(dialog), JpowerError.Business,
                "该通话没有对话文本，暂无内容可质检（人工坐席需先开通录音转写）");

        String prompt = Fc.isBlank(setting.getPrompt()) ? DEFAULT_PROMPT : setting.getPrompt();
        String reply = chat().chat(model.getUrl(), model.getApiKey(), model.getModel(),
                List.of(
                        Map.of("role", "system", "content", prompt),
                        Map.of("role", "user", "content", "通话对话记录：\n" + dialog)),
                0.2);
        JsonNode scores = parseScores(reply);

        QualityInspectDO inspect = new QualityInspectDO();
        inspect.setCallId(callId);
        inspect.setScoreService(clamp(scores.path("service").asInt(0)));
        inspect.setScoreBusiness(clamp(scores.path("business").asInt(0)));
        inspect.setScoreStandard(clamp(scores.path("standard").asInt(0)));
        inspect.setScoreEmotion(clamp(scores.path("emotion").asInt(0)));
        inspect.setScoreRecord(clamp(scores.path("record").asInt(0)));
        inspect.setComment(Fc.isBlank(scores.path("comment").asText(null))
                ? "AI 自动质检" : scores.path("comment").asText());
        inspect.setInspector(setting.getInspector());
        inspect.setSource(SOURCE_AUTO);
        create(inspect);
        log.info("[Quality] 自动质检完成==>>callId={}, model={}, total={}, level={}",
                callId, model.getName(), inspect.getTotalScore(), inspect.getLevel());
        return inspect;
    }

    @Override
    public void triggerAutoInspect(CallInfoDO call) {
        if (call == null || Fc.isNull(call.getId())) {
            return;
        }
        try {
            QualitySettingDO setting = getSetting();
            if (Fc.isNull(setting.getEnabled()) || setting.getEnabled() != 1) {
                return;
            }
            if (Fc.isNull(setting.getModelId())) {
                log.info("[Quality] 自动质检已开启但未配置模型，跳过==>>callId={}", call.getId());
                return;
            }
            int minSeconds = Fc.isNull(setting.getMinSeconds()) ? DEFAULT_MIN_SECONDS : setting.getMinSeconds();
            if (call.getCallTime() == null || call.getHangupTime() == null) {
                return;
            }
            long seconds = (call.getHangupTime().getTime() - call.getCallTime().getTime()) / 1000;
            if (seconds < minSeconds) {
                log.info("[Quality] 通话时长 {} 秒低于门槛 {} 秒，跳过自动质检==>>callId={}", seconds, minSeconds, call.getId());
                return;
            }
            if (existsInspect(call.getId())) {
                return;
            }
            if (Fc.isBlank(dialogText(call.getId()))) {
                log.info("[Quality] 通话无对话文本，跳过自动质检==>>callId={}", call.getId());
                return;
            }
            // 写库放到异步线程，挂断收尾不被模型响应时间拖住；异步线程没有租户上下文，显式补上
            final String tenantCode = Fc.isBlank(call.getTenantCode()) ? "000000" : call.getTenantCode();
            final Long callId = call.getId();
            ThreadUtil.execAsync(() -> {
                try {
                    TenantBroker.runAs(tenantCode, tenant -> autoInspect(callId));
                } catch (Exception e) {
                    log.warn("[Quality] 自动质检失败==>>callId={}, error={}", callId, e.getMessage(), e);
                }
            });
        } catch (Exception e) {
            log.warn("[Quality] 自动质检调度失败==>>callId={}, error={}", call.getId(), e.getMessage(), e);
        }
    }

    private QualitySettingDO defaultSetting() {
        QualitySettingDO setting = new QualitySettingDO();
        setting.setEnabled(0);
        setting.setSource(SOURCE_TEXT);
        setting.setInspector(DEFAULT_INSPECTOR);
        setting.setMinSeconds(DEFAULT_MIN_SECONDS);
        return setting;
    }

    /** 对话文本：明细按时间正序拼成「客户：…／机器人：…」，AI 通话本身就有，不需要再转写录音 */
    private String dialogText(Long callId) {
        List<CallInfoDetailDO> details = callInfoDetailDao.listByCallInfoId(callId);
        if (details.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (CallInfoDetailDO detail : details) {
            if (Fc.isBlank(detail.getMessage())) {
                continue;
            }
            sb.append(role(detail.getType())).append("：").append(detail.getMessage().trim()).append('\n');
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private String role(Integer type) {
        if (Fc.isNull(type)) {
            return "通话";
        }
        if (Fc.equalsValue(type, CallMessageTypeEnum.USER.toValue())) {
            return "客户";
        }
        if (Fc.equalsValue(type, CallMessageTypeEnum.TRANSFER.toValue())) {
            return "坐席";
        }
        return "机器人";
    }

    /** 模型回复可能带 ```json 包裹或前后废话，只截第一个 { 到最后一个 } 解析，字段缺失按 0 分 */
    private JsonNode parseScores(String reply) {
        JpowerAssert.isTrue(Fc.isNotBlank(reply), JpowerError.Business, "质检模型没有返回内容");
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        JpowerAssert.isTrue(start >= 0 && end > start, JpowerError.Business,
                "质检模型返回的不是 JSON：" + abbreviate(reply));
        try {
            return objectMapper.readTree(reply.substring(start, end + 1));
        } catch (Exception e) {
            throw new IllegalArgumentException("质检模型返回的 JSON 无法解析：" + abbreviate(reply), e);
        }
    }

    private String abbreviate(String text) {
        String value = text == null ? "" : text.trim();
        return value.length() <= 200 ? value : value.substring(0, 200) + "…";
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(ITEM_MAX, value));
    }

    private boolean existsInspect(Long callId) {
        return !qualityInspectDao.list(Wrappers.getQueryWrapper().eq(QualityInspectDO::getCallId, callId)).isEmpty();
    }

    private OpenAiChatClient chat() {
        if (chatClient == null) {
            synchronized (this) {
                if (chatClient == null) {
                    chatClient = new OpenAiChatClient(objectMapper);
                }
            }
        }
        return chatClient;
    }
}
