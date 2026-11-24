package com.qidiangk.xfhj.aster.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.QualityInspectDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.mapper.QualityInspectMapper;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualityInspectDO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualityInspectQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualitySummaryVO;
import com.qidiangk.xfhj.aster.service.ICallQualityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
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

    private final QualityInspectDao qualityInspectDao;
    private final CallInfoDao callInfoDao;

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
}
