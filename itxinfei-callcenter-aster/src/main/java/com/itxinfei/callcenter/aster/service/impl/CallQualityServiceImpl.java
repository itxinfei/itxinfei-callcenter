package com.itxinfei.callcenter.aster.service.impl;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.CallModelDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualityInspectDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualitySettingDao;
import com.itxinfei.callcenter.aster.internal.executor.AudioChainExecutors;
import com.itxinfei.callcenter.aster.dbs.dao.quality.mapper.QualityInspectMapper;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRecordTranscriptDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySettingDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySettingVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySummaryVO;
import com.itxinfei.callcenter.aster.realtime.cascaded.OpenAiChatClient;
import com.itxinfei.callcenter.aster.service.ICallQualityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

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
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallQualityServiceImpl extends BaseServiceImpl<QualityInspectMapper, QualityInspectDO>
        implements ICallQualityService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 五维固定顺序对应 score_service / score_business / score_standard / score_emotion / score_record 五列，key 不可改，名称/含义/满分可改 */
    private static final List<String> RULE_KEYS = List.of("service", "business", "standard", "emotion", "record");
    /** 内置默认评分规则，等价于原来的「五项各 0-20，90 优秀、70 合格」 */
    private static final String DEFAULT_RULES = """
            {"dimensions":[
              {"key":"service","name":"服务态度","hint":"语气礼貌、耐心、不敷衍","max":20},
              {"key":"business","name":"业务准确","hint":"答案正确、流程完整、无错漏","max":20},
              {"key":"standard","name":"沟通规范","hint":"开场收尾语规范、无禁语","max":20},
              {"key":"emotion","name":"情绪控制","hint":"不急不躁、能化解冲突","max":20},
              {"key":"record","name":"信息记录","hint":"关键信息完整、可追溯","max":20}],
             "excellent":90,"pass":70}""";
    /** 设置没配置时的兜底署名 */
    private static final String DEFAULT_INSPECTOR = "AI质检";
    private static final String SOURCE_TEXT = "TEXT";
    /** 文本来源：录音转写（人工/纯 IVR 通话没有对话明细，用 ASR 转写文本） */
    private static final String SOURCE_ASR = "ASR";
    private static final int DEFAULT_MIN_SECONDS = 10;
    /** 每日自动抽检默认比例：10%，仅作存量兜底，开关默认关 */
    private static final int DEFAULT_AUTO_SAMPLE_RATIO = 10;
    /** 质检来源：人工 */
    private static final int SOURCE_MANUAL = 1;
    /** 质检来源：自动 */
    private static final int SOURCE_AUTO = 2;

    private final QualityInspectDao qualityInspectDao;
    private final CallInfoDao callInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    private final QualitySettingDao qualitySettingDao;
    private final CallModelDao callModelDao;
    private final CallRecordTranscriptDao transcriptDao;
    private final ObjectMapper objectMapper;

    /** 文本大模型客户端按需创建：质检是低频动作，复用同一个 HttpClient 即可 */
    private volatile OpenAiChatClient chatClient;


    @Override
    public Pg<QualityInspectVO> page(QualityInspectQueryVO query) {
        Pg<QualityInspectDO> source = qualityInspectDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public QualityInspectVO detail(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "质检记录ID不能为空");
        QualityInspectDO inspect = getById(id);
        CallcenterAssert.notNull(inspect, CallcenterError.Business, "质检记录不存在");
        return toVO(inspect);
    }

    @Override
    public QualitySummaryVO summary(String beginTime, String endTime) {
        LocalDateTime start = parseTime(beginTime, false);
        LocalDateTime end = parseTime(endTime, true);
        CallcenterAssert.isTrue(start == null || end == null || start.isBefore(end), CallcenterError.Business,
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
        CallcenterAssert.notNull(inspect.getId(), CallcenterError.Business, "质检记录ID不能为空");
        CallcenterAssert.notNull(getById(inspect.getId()), CallcenterError.Business, "质检记录不存在");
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
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "质检记录不存在");
        return qualityInspectDao.removeById(id);
    }

    /** 通话必须存在，并把号码、分机、通话时间、录音 ID 冗余到质检记录上，列表不必再回表 */
    private void fillFromCall(QualityInspectDO inspect) {
        CallcenterAssert.notNull(inspect.getCallId(), CallcenterError.Business, "通话记录ID不能为空");
        CallInfoDO call = callInfoDao.getById(inspect.getCallId());
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话记录不存在：" + inspect.getCallId());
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

    /** 五维按后台规则校验（满分可配），总分求和，等级按占比对照优秀线/合格线 */
    private void computeScore(QualityInspectDO inspect) {
        QualityRules rules = readRules(getSetting().getRules());
        int service = score(inspect.getScoreService(), rules, 0);
        int business = score(inspect.getScoreBusiness(), rules, 1);
        int standard = score(inspect.getScoreStandard(), rules, 2);
        int emotion = score(inspect.getScoreEmotion(), rules, 3);
        int record = score(inspect.getScoreRecord(), rules, 4);
        int total = service + business + standard + emotion + record;
        inspect.setTotalScore(total);
        inspect.setLevel(levelOf(total, rules));
    }

    private int score(Integer value, QualityRules rules, int index) {
        DimensionRule dim = rules.dimensions.get(index);
        CallcenterAssert.notNull(value, CallcenterError.Business, "请完成「" + dim.name + "」打分");
        CallcenterAssert.isTrue(value >= 0 && value <= dim.max, CallcenterError.Business,
                "「" + dim.name + "」得分需在 0-" + dim.max + " 之间");
        return value;
    }

    /** 一条通话只保留一条有效质检记录，避免同一通电话重复打分 */
    private void checkCallUnique(Long callId, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().eq(QualityInspectDO::getCallId, callId);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(QualityInspectDO::getId, excludeId);
        }
        CallcenterAssert.isTrue(qualityInspectDao.list(wrapper).isEmpty(), CallcenterError.Business,
                "该通话已存在质检记录，请直接编辑原记录");
    }

    // ─────────────────────────── 自动质检 ───────────────────────────

    @Override
    public QualitySettingVO getSetting() {
        return toVO(currentSetting());
    }

    /** 读设置实体（含存量空值兜底），内部链路仍按实体口径用；对外只出 VO */
    private QualitySettingDO currentSetting() {
        QualitySettingDO setting = qualitySettingDao.getCurrent();
        if (setting == null) {
            return defaultSetting();
        }
        // 存量行字段可能为空，读取时补齐，前端表单不用处理 null
        setting.setEnabled(Fc.isNull(setting.getEnabled()) ? 0 : setting.getEnabled());
        setting.setSource(Fc.isBlank(setting.getSource()) ? SOURCE_TEXT : setting.getSource());
        setting.setInspector(Fc.isBlank(setting.getInspector()) ? DEFAULT_INSPECTOR : setting.getInspector());
        setting.setMinSeconds(Fc.isNull(setting.getMinSeconds()) ? DEFAULT_MIN_SECONDS : setting.getMinSeconds());
        // 存量行字段可能为空，读取时补齐：自动抽检默认关、比例默认 10%
        setting.setAutoSampleEnabled(Fc.isNull(setting.getAutoSampleEnabled()) ? 0 : setting.getAutoSampleEnabled());
        setting.setAutoSampleRatio(Fc.isNull(setting.getAutoSampleRatio())
                ? DEFAULT_AUTO_SAMPLE_RATIO : setting.getAutoSampleRatio());
        setting.setRules(Fc.isBlank(setting.getRules()) ? DEFAULT_RULES : setting.getRules());
        return setting;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveSetting(QualitySettingDO setting) {
        CallcenterAssert.notNull(setting, CallcenterError.Business, "质检设置不能为空");
        if (Fc.notNull(setting.getModelId())) {
            CallcenterAssert.notNull(callModelDao.getById(setting.getModelId()), CallcenterError.Business,
                    "质检模型不存在：" + setting.getModelId());
        }
        setting.setEnabled(Fc.notNull(setting.getEnabled()) && setting.getEnabled() == 1 ? 1 : 0);
        setting.setSource(Fc.isBlank(setting.getSource()) ? SOURCE_TEXT : setting.getSource().trim().toUpperCase());
        setting.setInspector(Fc.isBlank(setting.getInspector()) ? DEFAULT_INSPECTOR : setting.getInspector().trim());
        setting.setMinSeconds(Fc.isNull(setting.getMinSeconds()) || setting.getMinSeconds() < 0
                ? DEFAULT_MIN_SECONDS : setting.getMinSeconds());
        setting.setAutoSampleEnabled(Fc.notNull(setting.getAutoSampleEnabled()) && setting.getAutoSampleEnabled() == 1 ? 1 : 0);
        // 比例只在开启时校验：关闭状态下照常落库，下次开启时再拦
        if (setting.getAutoSampleEnabled() == 1) {
            CallcenterAssert.notNull(setting.getAutoSampleRatio(), CallcenterError.Business,
                    "开启自动抽检前请先设置抽检比例");
            CallcenterAssert.isTrue(setting.getAutoSampleRatio() >= 1 && setting.getAutoSampleRatio() <= 100,
                    CallcenterError.Business, "自动抽检比例必须在 1-100 之间");
        } else {
            setting.setAutoSampleRatio(Fc.isNull(setting.getAutoSampleRatio())
                    ? DEFAULT_AUTO_SAMPLE_RATIO : setting.getAutoSampleRatio());
        }
        // 评分规则留空表示用内置默认；填了就必须是合法的五维 JSON，格式错直接打回
        if (Fc.isNotBlank(setting.getRules())) {
            setting.setRules(writeRules(parseRules(setting.getRules())));
        } else {
            setting.setRules(null);
        }

        QualitySettingDO current = qualitySettingDao.getCurrent();
        if (current != null) {
            setting.setId(current.getId());
            return qualitySettingDao.updateById(setting);
        }
        setting.setId(null);
        return qualitySettingDao.save(setting);
    }

    @Override
    public QualityInspectVO autoInspect(Long callId) {
        CallcenterAssert.notNull(callId, CallcenterError.Business, "通话记录ID不能为空");
        QualitySettingVO setting = getSetting();
        CallcenterAssert.notNull(setting.getModelId(), CallcenterError.Business,
                "还没有配置质检模型，请先在「质检设置」里选择用于质检的模型");
        ModelDO model = callModelDao.getById(setting.getModelId());
        CallcenterAssert.notNull(model, CallcenterError.Business, "质检模型不存在：" + setting.getModelId());
        CallcenterAssert.isTrue(Fc.isNotBlank(model.getUrl()) && Fc.isNotBlank(model.getModel()),
                CallcenterError.Business, "质检模型的地址或模型名未填完整：" + model.getName());
        CallInfoDO call = callInfoDao.getById(callId);
        CallcenterAssert.notNull(call, CallcenterError.Business, "通话记录不存在：" + callId);
        CallcenterAssert.isTrue(!existsInspect(callId), CallcenterError.Business,
                "该通话已存在质检记录，请直接编辑原记录");
        String dialog = dialogText(callId, setting);
        CallcenterAssert.isTrue(Fc.isNotBlank(dialog), CallcenterError.Business,
                "该通话没有对话文本，暂无内容可质检（人工坐席需先开通录音转写）");

        QualityRules rules = readRules(setting.getRules());
        String prompt = buildPrompt(setting.getPrompt(), rules);
        String reply = chat().chat(model.getUrl(), model.getApiKey(), model.getModel(),
                List.of(
                        Map.of("role", "system", "content", prompt),
                        Map.of("role", "user", "content", "通话对话记录：\n" + dialog)),
                0.2);
        JsonNode scores = parseScores(reply);

        QualityInspectDO inspect = new QualityInspectDO();
        inspect.setCallId(callId);
        inspect.setScoreService(clamp(scores.path("service").asInt(0), rules, 0));
        inspect.setScoreBusiness(clamp(scores.path("business").asInt(0), rules, 1));
        inspect.setScoreStandard(clamp(scores.path("standard").asInt(0), rules, 2));
        inspect.setScoreEmotion(clamp(scores.path("emotion").asInt(0), rules, 3));
        inspect.setScoreRecord(clamp(scores.path("record").asInt(0), rules, 4));
        inspect.setComment(Fc.isBlank(scores.path("comment").asText(null))
                ? "AI 自动质检" : scores.path("comment").asText());
        inspect.setInspector(setting.getInspector());
        inspect.setSource(SOURCE_AUTO);
        create(inspect);
        log.info("[Quality] 自动质检完成==>>callId={}, model={}, total={}, level={}",
                callId, model.getName(), inspect.getTotalScore(), inspect.getLevel());
        // 回读一次再转出参：响应里要带上库里的 createTime，而不是内存里那份
        QualityInspectDO saved = getById(inspect.getId());
        return toVO(saved != null ? saved : inspect);
    }

    @Override
    public void triggerAutoInspect(CallInfoDO call) {
        if (call == null || Fc.isNull(call.getId())) {
            return;
        }
        try {
            QualitySettingVO setting = getSetting();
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
            if (Fc.isBlank(dialogText(call.getId(), setting))) {
                log.info("[Quality] 通话无对话文本，跳过自动质检==>>callId={}, source={}", call.getId(), setting.getSource());
                return;
            }
            // 写库放到异步线程，挂断收尾不被模型响应时间拖住；异步线程没有租户上下文，显式补上
            final String tenantCode = Fc.isBlank(call.getTenantCode()) ? "000000" : call.getTenantCode();
            final Long callId = call.getId();
            // DEC-11：自动质检走音频链路有界池，不再用 Hutool 无界缓存池
            AudioChainExecutors.executeTask(() -> {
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
        setting.setRules(DEFAULT_RULES);
        return setting;
    }

    // ─────────────────────────── 评分规则（后台可配，不动代码） ───────────────────────────

    /** 读规则：空/格式坏都回退内置默认并打 WARN，保证质检这条链路永远跑得下去 */
    private QualityRules readRules(String json) {
        if (Fc.isBlank(json)) {
            return parseRules(DEFAULT_RULES);
        }
        try {
            return parseRules(json);
        } catch (Exception e) {
            log.warn("[Quality] 评分规则不合法，回退内置默认==>>error={}", e.getMessage());
            return parseRules(DEFAULT_RULES);
        }
    }

    /** 解析并校验规则；五维 key 必须与固定顺序一致（对应五个 score_* 列），满分和等级线要合理 */
    private QualityRules parseRules(String json) {
        QualityRules rules;
        try {
            rules = objectMapper.readValue(json, QualityRules.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("评分规则不是合法 JSON：" + abbreviate(json), e);
        }
        CallcenterAssert.notNull(rules.dimensions, CallcenterError.Business, "评分规则缺少 dimensions");
        CallcenterAssert.isTrue(rules.dimensions.size() == RULE_KEYS.size(), CallcenterError.Business,
                "评分规则必须是 " + RULE_KEYS.size() + " 个维度，当前 " + rules.dimensions.size() + " 个");
        for (int i = 0; i < RULE_KEYS.size(); i++) {
            DimensionRule dim = rules.dimensions.get(i);
            CallcenterAssert.notNull(dim, CallcenterError.Business, "评分规则第 " + (i + 1) + " 个维度为空");
            CallcenterAssert.isTrue(Fc.equalsValue(RULE_KEYS.get(i), dim.key), CallcenterError.Business,
                    "评分规则第 " + (i + 1) + " 个维度的 key 必须是 " + RULE_KEYS.get(i));
            CallcenterAssert.isTrue(Fc.isNotBlank(dim.name), CallcenterError.Business,
                    "评分规则第 " + (i + 1) + " 个维度缺少名称");
            CallcenterAssert.isTrue(Fc.notNull(dim.max) && dim.max >= 1 && dim.max <= 100, CallcenterError.Business,
                    "「" + dim.name + "」满分需在 1-100 之间");
            dim.name = dim.name.trim();
            dim.key = dim.key.trim();
            dim.hint = Fc.isBlank(dim.hint) ? "" : dim.hint.trim();
        }
        CallcenterAssert.isTrue(Fc.notNull(rules.excellent) && rules.excellent >= 0 && rules.excellent <= 100,
                CallcenterError.Business, "优秀线需在 0-100 之间");
        CallcenterAssert.isTrue(Fc.notNull(rules.pass) && rules.pass >= 0 && rules.pass <= 100,
                CallcenterError.Business, "合格线需在 0-100 之间");
        CallcenterAssert.isTrue(rules.excellent > rules.pass, CallcenterError.Business, "优秀线必须高于合格线");
        return rules;
    }

    /** 规范化输出，后台存库的 JSON 永远是干净的固定结构 */
    private String writeRules(QualityRules rules) {
        try {
            return objectMapper.writeValueAsString(rules);
        } catch (Exception e) {
            throw new IllegalArgumentException("评分规则序列化失败：" + e.getMessage(), e);
        }
    }

    /** 没填自定义评分要求时，按后台规则拼提示词：维度名称、含义、满分都来自配置 */
    private String buildPrompt(String customPrompt, QualityRules rules) {
        if (Fc.isNotBlank(customPrompt)) {
            return customPrompt;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("你是呼叫中心质检员。根据下面这通电话的对话记录按五个维度打分，每项给 0 到该项满分的整数：\n");
        for (DimensionRule dim : rules.dimensions) {
            sb.append(dim.key).append(' ').append(dim.name);
            if (Fc.isNotBlank(dim.hint)) {
                sb.append("（").append(dim.hint).append("）");
            }
            sb.append("，0-").append(dim.max).append(" 分\n");
        }
        sb.append("只输出一个 JSON 对象，不要任何解释、不要代码块标记，格式：\n{");
        for (int i = 0; i < rules.dimensions.size(); i++) {
            DimensionRule dim = rules.dimensions.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(dim.key).append("\":").append(Math.round(dim.max * 0.9));
        }
        sb.append(",\"comment\":\"一句话点评\"}");
        return sb.toString();
    }

    /** 等级按「总分占满分比例」对照优秀线/合格线，满分被改小也不失真 */
    private int levelOf(int total, QualityRules rules) {
        int maxTotal = rules.maxTotal();
        if (maxTotal <= 0) {
            return 3;
        }
        int percent = (int) Math.round(total * 100.0 / maxTotal);
        return percent >= rules.excellent ? 1 : (percent >= rules.pass ? 2 : 3);
    }

    @Override
    public int levelOfScore(int total) {
        return levelOf(total, readRules(getSetting().getRules()));
    }

    private int clamp(int value, QualityRules rules, int index) {
        return Math.max(0, Math.min(rules.dimensions.get(index).max, value));
    }

    /** 评分规则载体：五维名称/含义/满分 + 两条等级线，全部来自后台 JSON */
    public static class QualityRules {
        public List<DimensionRule> dimensions;
        public Integer excellent;
        public Integer pass;

        public int maxTotal() {
            int total = 0;
            if (dimensions != null) {
                for (DimensionRule dim : dimensions) {
                    total += Fc.isNull(dim.max) ? 0 : dim.max;
                }
            }
            return total;
        }
    }

    public static class DimensionRule {
        public String key;
        public String name;
        public String hint;
        public Integer max;
    }

    /**
     * 对话文本：按设置的文本来源取。
     * <ul>
     *   <li>TEXT：明细按时间正序拼成「客户：…／机器人：…」，AI 通话本身就有；</li>
     *   <li>ASR：读录音转写表 {@code call_record_transcript} 的全文，供人工/纯 IVR 通话使用。</li>
     * </ul>
     */
    private String dialogText(Long callId, QualitySettingVO setting) {
        if (setting != null && SOURCE_ASR.equalsIgnoreCase(setting.getSource())) {
            return asrText(callId);
        }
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

    /**
     * ASR 全文：聚合该通话所有转写成功的录音段（主录音 + 各转接段），按转写完成时间正序拼接。
     * 未转写/全部失败返回 null（由调用方提示先开通录音转写）。
     */
    private String asrText(Long callId) {
        List<CallRecordTranscriptDO> rows = transcriptDao.list(Wrappers.getQueryWrapper()
                .eq(CallRecordTranscriptDO::getCallId, String.valueOf(callId))
                .eq(CallRecordTranscriptDO::getStatus, 1)
                .orderBy(CallRecordTranscriptDO::getCreateTime, true));
        StringBuilder sb = new StringBuilder();
        for (CallRecordTranscriptDO row : rows) {
            if (Fc.isNotBlank(row.getTextContent())) {
                sb.append(row.getTextContent().trim()).append('\n');
            }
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
        CallcenterAssert.isTrue(Fc.isNotBlank(reply), CallcenterError.Business, "质检模型没有返回内容");
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        CallcenterAssert.isTrue(start >= 0 && end > start, CallcenterError.Business,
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

    private boolean existsInspect(Long callId) {
        return !qualityInspectDao.list(Wrappers.getQueryWrapper().eq(QualityInspectDO::getCallId, callId)).isEmpty();
    }

    /** 质检记录出参：只带页面要用的业务字段，基类内部口径不进 VO */
    private QualityInspectVO toVO(QualityInspectDO entity) {
        if (entity == null) {
            return null;
        }
        QualityInspectVO vo = new QualityInspectVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    /** 质检设置出参：同上，设置没有时间展示需求，故不带 createTime */
    private QualitySettingVO toVO(QualitySettingDO entity) {
        if (entity == null) {
            return null;
        }
        QualitySettingVO vo = new QualitySettingVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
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
