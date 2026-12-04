package com.itxinfei.xfhj.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.xfhj.aster.dbs.dao.quality.QualityAppealDao;
import com.itxinfei.xfhj.aster.dbs.dao.quality.QualityInspectDao;
import com.itxinfei.xfhj.aster.dbs.entity.quality.QualityAppealDO;
import com.itxinfei.xfhj.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.xfhj.aster.pojo.vo.quality.QualityAppealQueryVO;
import com.itxinfei.xfhj.aster.service.ICallQualityService;
import com.itxinfei.xfhj.aster.service.IQualityAppealService;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.rsp.Pg;
import com.itxinfei.xfhj.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 质检申诉 Service 实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityAppealServiceImpl implements IQualityAppealService {

    /** 申诉状态：1 待处理，2 已通过，3 已驳回 */
    private static final int STATUS_PENDING = 1;
    private static final int STATUS_PASSED = 2;
    private static final int STATUS_REJECTED = 3;

    private final QualityAppealDao qualityAppealDao;
    private final QualityInspectDao qualityInspectDao;
    private final ICallQualityService callQualityService;

    @Override
    public Pg<QualityAppealDO> page(QualityAppealQueryVO query) {
        return qualityAppealDao.page(query);
    }

    @Override
    public boolean submit(Long inspectId, String reason) {
        JpowerAssert.notNull(inspectId, JpowerError.Arg, "质检记录ID 不能为空");
        JpowerAssert.isTrue(StrUtil.isNotBlank(reason), JpowerError.Arg, "申诉理由不能为空");

        QualityInspectDO inspect = qualityInspectDao.getById(inspectId);
        JpowerAssert.notNull(inspect, JpowerError.Business, "质检记录不存在或已删除");

        Long exists = qualityAppealDao.count(Wrappers.getQueryWrapper()
                .eq(QualityAppealDO::getInspectId, inspectId));
        JpowerAssert.isTrue(exists == null || exists == 0, JpowerError.Business,
                "该质检记录已有申诉在处理，请等复核结果");

        QualityAppealDO appeal = new QualityAppealDO()
                .setInspectId(inspectId)
                .setPhone(inspect.getPhone())
                .setExtension(inspect.getExtension())
                .setOriginalScore(inspect.getTotalScore())
                .setStatus(STATUS_PENDING)
                .setReason(reason.trim());
        qualityAppealDao.save(appeal);
        log.info("[申诉] 提交申诉 inspectId={}, appealId={}", inspectId, appeal.getId());
        return true;
    }

    @Override
    public boolean review(Long id, boolean pass, String reply, Integer revisedScore, String reviewer) {
        JpowerAssert.notNull(id, JpowerError.Arg, "申诉ID 不能为空");
        QualityAppealDO appeal = qualityAppealDao.getById(id);
        JpowerAssert.notNull(appeal, JpowerError.Business, "申诉记录不存在或已删除");
        JpowerAssert.isTrue(Fc.equalsValue(appeal.getStatus(), STATUS_PENDING), JpowerError.Business,
                "这条申诉已经复核过了");

        if (pass) {
            // 通过但没填修正分：只确认采纳，原评分不动
            if (!Fc.isNull(revisedScore)) {
                JpowerAssert.isTrue(revisedScore >= 0 && revisedScore <= 100, JpowerError.Business,
                        "修正总分必须在 0-100 之间");
                applyRevisedScore(appeal.getInspectId(), revisedScore);
            }
            appeal.setStatus(STATUS_PASSED);
        } else {
            JpowerAssert.isTrue(StrUtil.isNotBlank(reply), JpowerError.Arg, "驳回时必须给坐席一个说法");
            appeal.setStatus(STATUS_REJECTED);
        }
        appeal.setReply(StrUtil.isBlank(reply) ? null : reply.trim());
        appeal.setReviewer(StrUtil.isBlank(reviewer) ? null : reviewer.trim());
        appeal.setReviewTime(LocalDateTime.now());
        qualityAppealDao.updateById(appeal);
        log.info("[申诉] 复核完成 appealId={}, pass={}, reviewer={}", id, pass, reviewer);
        return true;
    }

    /** 改判：更新总分为修正值，等级按当前评分规则重算，五维得分保持原样（改判只动总分与等级） */
    private void applyRevisedScore(Long inspectId, int revisedScore) {
        QualityInspectDO inspect = qualityInspectDao.getById(inspectId);
        if (inspect == null) {
            log.warn("[申诉] 改判跳过：质检记录不存在 inspectId={}", inspectId);
            return;
        }
        inspect.setTotalScore(revisedScore);
        inspect.setLevel(callQualityService.levelOfScore(revisedScore));
        qualityInspectDao.updateById(inspect);
    }
}
