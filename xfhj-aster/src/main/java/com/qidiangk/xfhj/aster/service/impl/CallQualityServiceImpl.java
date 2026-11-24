package com.qidiangk.xfhj.aster.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.QualityInspectDao;
import com.qidiangk.xfhj.aster.dbs.dao.quality.mapper.QualityInspectMapper;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.quality.QualityInspectDO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualityInspectQueryVO;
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

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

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
