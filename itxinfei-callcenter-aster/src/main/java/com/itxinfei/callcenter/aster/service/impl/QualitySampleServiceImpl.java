package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualityInspectDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualitySampleDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualitySampleItemDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleItemDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySettingVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleItemVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.ReviewVO;
import com.itxinfei.callcenter.aster.service.ICallQualityService;
import com.itxinfei.callcenter.aster.service.IQualitySampleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 质检抽检与复核服务实现
 *
 * <p>执行抽检不加事务：单条自动质检自带独立事务，一条失败不能把整批回滚掉，
 * 失败明细照常留痕（inspect_id 为空），后续可重新触发。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualitySampleServiceImpl implements IQualitySampleService {

    /** 单次抽检候选池上限，防时间范围过大拖垮内存 */
    private static final int CANDIDATE_LIMIT = 5000;
    /** 与质检设置里的默认值保持一致：每日自动抽检比例 10% */
    private static final int DEFAULT_AUTO_SAMPLE_RATIO = 10;

    private final QualitySampleDao qualitySampleDao;
    private final QualitySampleItemDao qualitySampleItemDao;
    private final QualityInspectDao qualityInspectDao;
    private final CallInfoDao callInfoDao;
    private final ICallQualityService callQualityService;

    @Override
    public boolean create(SampleSaveVO vo) {
        CallcenterAssert.isTrue(vo.getRatio() >= 1 && vo.getRatio() <= 100, CallcenterError.Business,
                "抽检比例必须在 1-100 之间");
        CallcenterAssert.notTrue(vo.getBeginTime().after(vo.getEndTime()), CallcenterError.Business,
                "起始时间不能晚于结束时间");
        QualitySampleDO sample = new QualitySampleDO()
                .setName(StrUtil.trim(vo.getName()))
                .setRatio(vo.getRatio())
                .setBeginTime(vo.getBeginTime())
                .setEndTime(vo.getEndTime())
                .setStatus(0)
                .setTotalCount(0)
                .setSuccessCount(0)
                .setRemark(vo.getRemark());
        return qualitySampleDao.save(sample);
    }

    @Override
    public QualitySampleDO autoSampleDaily() {
        QualitySettingVO setting = callQualityService.getSetting();
        if (!Fc.equalsValue(setting.getAutoSampleEnabled(), 1)) {
            return null;
        }
        int ratio = Fc.isNull(setting.getAutoSampleRatio()) ? DEFAULT_AUTO_SAMPLE_RATIO : setting.getAutoSampleRatio();
        CallcenterAssert.isTrue(ratio >= 1 && ratio <= 100, CallcenterError.Business,
                "自动抽检比例必须在 1-100 之间");

        LocalDate yesterday = LocalDate.now().minusDays(1);
        ZoneId zone = ZoneId.systemDefault();
        Date begin = Date.from(yesterday.atStartOfDay(zone).toInstant());
        Date end = Date.from(yesterday.atTime(23, 59, 59).atZone(zone).toInstant());
        String name = "自动抽检 " + yesterday;

        // 同一天重复触发只保留第一条，避免整批质检重跑
        Long exists = qualitySampleDao.count(Wrappers.getQueryWrapper()
                .eq(QualitySampleDO::getName, name)
                .eq(QualitySampleDO::getBeginTime, begin)
                .eq(QualitySampleDO::getEndTime, end));
        if (exists != null && exists > 0) {
            log.info("[抽检] 昨日自动抽检任务已存在，跳过 name={}", name);
            return null;
        }

        QualitySampleDO sample = new QualitySampleDO()
                .setName(name)
                .setRatio(ratio)
                .setBeginTime(begin)
                .setEndTime(end)
                .setStatus(0)
                .setTotalCount(0)
                .setSuccessCount(0)
                .setRemark("系统按质检设置自动生成");
        qualitySampleDao.save(sample);
        log.info("[抽检] 自动生成昨日抽检任务 id={}, ratio={}%", sample.getId(), ratio);
        return sample;
    }

    @Override
    public void run(Long id) {
        QualitySampleDO sample = qualitySampleDao.getById(id);
        CallcenterAssert.notNull(sample, CallcenterError.Business, "抽检任务不存在：" + id);
        CallcenterAssert.notTrue(Fc.equalsValue(sample.getStatus(), 1), CallcenterError.Business,
                "任务已执行过，不能重复抽检");

        String tenantCode = StrUtil.blankToDefault(TenantContextHolder.getTenantCode(), "000000");
        TenantBroker.runAs(tenantCode, tenant -> doRun(sample));
    }

    private void doRun(QualitySampleDO sample) {
        List<Long> candidateIds = callInfoDao.list(Wrappers.getQueryWrapper()
                        .select(CallInfoDO::getId)
                        .isNotNull(CallInfoDO::getAnswerTime)
                        .ge(CallInfoDO::getCallTime, sample.getBeginTime())
                        .le(CallInfoDO::getCallTime, sample.getEndTime())
                        .limit(CANDIDATE_LIMIT))
                .stream().map(CallInfoDO::getId).collect(Collectors.toList());
        if (candidateIds.isEmpty()) {
            log.info("[抽检] 范围内没有可抽检的已接通通话 sampleId={}", sample.getId());
            sample.setStatus(1).setTotalCount(0).setSuccessCount(0);
            qualitySampleDao.updateById(sample);
            return;
        }
        // 已有质检结果的不再重复抽，人工结果优先保留
        List<Long> inspected = qualityInspectDao.list(Wrappers.getQueryWrapper()
                        .select(QualityInspectDO::getCallId)
                        .in(QualityInspectDO::getCallId, candidateIds))
                .stream().map(QualityInspectDO::getCallId).collect(Collectors.toSet())
                .stream().toList();
        List<Long> pool = new ArrayList<>(candidateIds.stream()
                .filter(callId -> !inspected.contains(callId)).toList());
        Collections.shuffle(pool);

        int total = pool.size();
        int need = Math.max(1, (int) Math.ceil(total * sample.getRatio() / 100.0));
        List<Long> picked = pool.subList(0, Math.min(need, total));

        int success = 0;
        for (Long callId : picked) {
            Long inspectId = null;
            try {
                QualityInspectVO inspect = callQualityService.autoInspect(callId);
                inspectId = inspect.getId();
                success++;
            } catch (Exception exception) {
                log.warn("[抽检] 单条自动质检失败，明细仍保留 callId={}, error={}",
                        callId, exception.getMessage());
            }
            qualitySampleItemDao.save(new QualitySampleItemDO()
                    .setSampleId(sample.getId())
                    .setCallId(callId)
                    .setInspectId(inspectId)
                    .setStatus(0));
        }
        sample.setStatus(1).setTotalCount(picked.size()).setSuccessCount(success);
        qualitySampleDao.updateById(sample);
        log.info("[抽检] 执行完成 sampleId={}, 抽取={}, 成功质检={}", sample.getId(), picked.size(), success);
    }

    @Override
    public Pg<QualitySampleVO> page(SampleQueryVO query) {
        Pg<QualitySampleDO> source = qualitySampleDao.getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .like(QualitySampleDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                        .eq(QualitySampleDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()))
                        .orderBy(QualitySampleDO::getCreateTime, false),
                QualitySampleDO.class);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    /** 抽检任务出参：只带页面要用的字段；beginTime/endTime 照抄实体的 Date 类型，序列化形态不变 */
    private QualitySampleVO toVO(QualitySampleDO entity) {
        if (entity == null) {
            return null;
        }
        QualitySampleVO vo = new QualitySampleVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    @Override
    public Pg<SampleItemVO> items(Long sampleId) {
        return qualitySampleItemDao.pageItems(sampleId);
    }

    @Override
    public void review(Long itemId, ReviewVO vo) {
        QualitySampleItemDO item = qualitySampleItemDao.getById(itemId);
        CallcenterAssert.notNull(item, CallcenterError.Business, "抽检明细不存在：" + itemId);
        // 已复核明细不允许二次复核覆盖分数与复核时间（D-T3-01）
        CallcenterAssert.notTrue(Fc.equalsValue(1, item.getStatus()), CallcenterError.Business, "该明细已复核，不能重复复核");
        CallcenterAssert.notNull(item.getInspectId(), CallcenterError.Business,
                "该明细尚未生成质检记录，不能复核");
        QualityInspectDO inspect = qualityInspectDao.getById(item.getInspectId());
        CallcenterAssert.notNull(inspect, CallcenterError.Business, "质检记录不存在：" + item.getInspectId());

        inspect.setScoreService(scoreOrNull(vo.getScoreService(), inspect.getScoreService()));
        inspect.setScoreBusiness(scoreOrNull(vo.getScoreBusiness(), inspect.getScoreBusiness()));
        inspect.setScoreStandard(scoreOrNull(vo.getScoreStandard(), inspect.getScoreStandard()));
        inspect.setScoreEmotion(scoreOrNull(vo.getScoreEmotion(), inspect.getScoreEmotion()));
        inspect.setScoreRecord(scoreOrNull(vo.getScoreRecord(), inspect.getScoreRecord()));
        int total = inspect.getScoreService() + inspect.getScoreBusiness() + inspect.getScoreStandard()
                + inspect.getScoreEmotion() + inspect.getScoreRecord();
        inspect.setTotalScore(total).setLevel(levelOf(total));
        inspect.setComment(StrUtil.blankToDefault(vo.getComment(), inspect.getComment()));
        qualityInspectDao.updateById(inspect);

        item.setStatus(1)
                .setReviewer(StrUtil.trimToNull(vo.getReviewer()))
                .setReviewTime(new Date())
                .setReviewComment(inspect.getComment());
        qualitySampleItemDao.updateById(item);
    }

    @Override
    public boolean delete(Long id) {
        CallcenterAssert.notNull(qualitySampleDao.getById(id), CallcenterError.Business, "抽检任务不存在：" + id);
        qualitySampleItemDao.remove(Wrappers.getQueryWrapper()
                .eq(QualitySampleItemDO::getSampleId, id));
        return qualitySampleDao.removeById(id);
    }

    /**
     * 分数缺省沿用原值；给了就必须落在 0-20，越界直接拒绝而不是静默夹断
     */
    private Integer scoreOrNull(Integer input, Integer original) {
        if (input == null) {
            return original;
        }
        CallcenterAssert.isTrue(input >= 0 && input <= 20, CallcenterError.Business, "分数需在 0-20 之间");
        return input;
    }

    /**
     * 沿用 docs/42 口径：总分>=90 优秀(1)，70-89 合格(2)，<70 待改进(3)
     */
    private Integer levelOf(int total) {
        if (total >= 90) {
            return 1;
        }
        return total >= 70 ? 2 : 3;
    }
}
