package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualityAppealDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualityInspectDao;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityAppealDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityAppealQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityAppealVO;
import com.itxinfei.callcenter.aster.service.ICallQualityService;
import com.itxinfei.callcenter.aster.service.IQualityAppealService;
import org.springframework.beans.BeanUtils;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 质检申诉 Service 实现
 *
 * @author itxinfei（心飞为你飞）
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
    public Pg<QualityAppealVO> page(QualityAppealQueryVO query) {
        Pg<QualityAppealDO> source = qualityAppealDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    /** 申诉出参：只带页面要用的字段，基类内部口径不进 VO */
    private QualityAppealVO toVO(QualityAppealDO entity) {
        if (entity == null) {
            return null;
        }
        QualityAppealVO vo = new QualityAppealVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    @Override
    public boolean submit(Long inspectId, String reason) {
        CallcenterAssert.notNull(inspectId, CallcenterError.Arg, "质检记录ID 不能为空");
        CallcenterAssert.isTrue(StrUtil.isNotBlank(reason), CallcenterError.Arg, "申诉理由不能为空");

        QualityInspectDO inspect = qualityInspectDao.getById(inspectId);
        CallcenterAssert.notNull(inspect, CallcenterError.Business, "质检记录不存在或已删除");

        Long exists = qualityAppealDao.count(Wrappers.getQueryWrapper()
                .eq(QualityAppealDO::getInspectId, inspectId));
        CallcenterAssert.isTrue(exists == null || exists == 0, CallcenterError.Business,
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
        CallcenterAssert.notNull(id, CallcenterError.Arg, "申诉ID 不能为空");
        QualityAppealDO appeal = qualityAppealDao.getById(id);
        CallcenterAssert.notNull(appeal, CallcenterError.Business, "申诉记录不存在或已删除");
        CallcenterAssert.isTrue(Fc.equalsValue(appeal.getStatus(), STATUS_PENDING), CallcenterError.Business,
                "这条申诉已经复核过了");

        if (pass) {
            // 通过但没填修正分：只确认采纳，原评分不动
            if (!Fc.isNull(revisedScore)) {
                CallcenterAssert.isTrue(revisedScore >= 0 && revisedScore <= 100, CallcenterError.Business,
                        "修正总分必须在 0-100 之间");
                applyRevisedScore(appeal.getInspectId(), revisedScore);
            }
            appeal.setStatus(STATUS_PASSED);
        } else {
            CallcenterAssert.isTrue(StrUtil.isNotBlank(reply), CallcenterError.Arg, "驳回时必须给坐席一个说法");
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
