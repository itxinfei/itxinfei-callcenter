package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualityInspectDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualitySampleDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.QualitySampleItemDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleItemDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.ReviewVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleSaveVO;
import com.itxinfei.callcenter.aster.service.ICallQualityService;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 质检抽检实测：比例与时间校验、按比例抽取、单条失败留痕、复核改分与越界拒绝。
 *
 * @author itxinfei（心飞为你飞）
 */
class QualitySampleServiceImplTest {

    private QualitySampleDao qualitySampleDao;
    private QualitySampleItemDao qualitySampleItemDao;
    private QualityInspectDao qualityInspectDao;
    private CallInfoDao callInfoDao;
    private ICallQualityService callQualityService;
    private QualitySampleServiceImpl service;

    @BeforeEach
    void setUp() {
        qualitySampleDao = mock(QualitySampleDao.class);
        qualitySampleItemDao = mock(QualitySampleItemDao.class);
        qualityInspectDao = mock(QualityInspectDao.class);
        callInfoDao = mock(CallInfoDao.class);
        callQualityService = mock(ICallQualityService.class);
        service = new QualitySampleServiceImpl(qualitySampleDao, qualitySampleItemDao,
                qualityInspectDao, callInfoDao, callQualityService);
    }

    @Test
    void createRejectsBadRatioAndInvertedRange() {
        SampleSaveVO badRatio = vo(0, daysAgo(2), daysAgo(1));
        CallcenterException ex1 = assertThrows(CallcenterException.class, () -> service.create(badRatio));
        assertEquals(true, ex1.getMessage().contains("抽检比例"));

        SampleSaveVO inverted = vo(50, daysAgo(1), daysAgo(2));
        assertThrows(CallcenterException.class, () -> service.create(inverted));
    }

    @Test
    void runPicksByRatioAndKeepsFailedItems() {
        // 比例 100% 让 6 条候选全部入抽，避免 shuffle 抽签导致"指定哪条失败"变成碰运气
        QualitySampleDO sample = sample(100);
        when(qualitySampleDao.getById(1L)).thenReturn(sample);
        // 6 个候选，无已质检
        when(callInfoDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(calls(6));
        when(qualityInspectDao.list(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(List.of());
        // 其余成功；callId=2 的自动质检失败（后写的具体 stub 优先）
        when(callQualityService.autoInspect(org.mockito.ArgumentMatchers.anyLong()))
                .thenAnswer(invocation -> new QualityInspectVO().setId(invocation.getArgument(0, Long.class)));
        when(callQualityService.autoInspect(2L))
                .thenThrow(new CallcenterException("该通话没有对话文本"));

        service.run(1L);

        // 6 条全抽
        ArgumentCaptor<QualitySampleItemDO> itemCaptor =
                ArgumentCaptor.forClass(QualitySampleItemDO.class);
        verify(qualitySampleItemDao, times(6)).save(itemCaptor.capture());
        long nullInspect = itemCaptor.getAllValues().stream()
                .filter(item -> item.getInspectId() == null).count();
        assertEquals(1, nullInspect, "一条质检失败的明细应保留且 inspectId 为空");

        ArgumentCaptor<QualitySampleDO> sampleCaptor =
                ArgumentCaptor.forClass(QualitySampleDO.class);
        verify(qualitySampleDao).updateById(sampleCaptor.capture());
        QualitySampleDO updated = sampleCaptor.getValue();
        assertEquals(1, updated.getStatus());
        assertEquals(6, updated.getTotalCount());
        assertEquals(5, updated.getSuccessCount());
    }

    @Test
    void reviewRejectsScoreOutOfRange() {
        when(qualitySampleItemDao.getById(7L)).thenReturn(item(7L, 9L));
        when(qualityInspectDao.getById(9L)).thenReturn(inspect(9L));

        ReviewVO vo = new ReviewVO();
        vo.setScoreService(25);
        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.review(7L, vo));
        assertEquals(true, ex.getMessage().contains("0-20"));
    }

    @Test
    void reviewUpdatesScoresAndMarksItemReviewed() {
        QualityInspectDO inspect = inspect(9L);
        when(qualitySampleItemDao.getById(7L)).thenReturn(item(7L, 9L));
        when(qualityInspectDao.getById(9L)).thenReturn(inspect);

        ReviewVO vo = new ReviewVO();
        vo.setScoreService(18);
        vo.setReviewer("张三");
        vo.setComment("复听确认");
        service.review(7L, vo);

        ArgumentCaptor<QualityInspectDO> inspectCaptor =
                ArgumentCaptor.forClass(QualityInspectDO.class);
        verify(qualityInspectDao).updateById(inspectCaptor.capture());
        QualityInspectDO saved = inspectCaptor.getValue();
        assertEquals(18 + 18 + 18 + 18 + 18, saved.getTotalScore(), "缺省项沿用原值后求和");
        assertEquals(1, saved.getLevel(), ">=90 应为优秀");
        assertEquals("复听确认", saved.getComment());

        ArgumentCaptor<QualitySampleItemDO> itemCaptor =
                ArgumentCaptor.forClass(QualitySampleItemDO.class);
        verify(qualitySampleItemDao).updateById(itemCaptor.capture());
        QualitySampleItemDO reviewed = itemCaptor.getValue();
        assertEquals(1, reviewed.getStatus());
        assertEquals("张三", reviewed.getReviewer());
        assertNotNull(reviewed.getReviewTime());
    }

    @Test
    void reviewRejectsAlreadyReviewedItem() {
        when(qualitySampleItemDao.getById(7L)).thenReturn(item(7L, 9L).setStatus(1));

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.review(7L, new ReviewVO()));
        assertEquals(true, ex.getMessage().contains("已复核"));
        // 拒绝发生在写库之前，避免二次复核覆盖分数与复核时间（D-T3-01）
        verify(qualityInspectDao, never()).updateById(any());
    }

    private SampleSaveVO vo(int ratio, Date begin, Date end) {
        SampleSaveVO vo = new SampleSaveVO();
        vo.setName("冒烟任务");
        vo.setRatio(ratio);
        vo.setBeginTime(begin);
        vo.setEndTime(end);
        return vo;
    }

    private Date daysAgo(int days) {
        return new Date(System.currentTimeMillis() - days * 86_400_000L);
    }

    private QualitySampleDO sample(int ratio) {
        QualitySampleDO sample = new QualitySampleDO();
        sample.setId(1L).setName("冒烟").setRatio(ratio)
                .setBeginTime(daysAgo(2)).setEndTime(daysAgo(1)).setStatus(0);
        return sample;
    }

    private List<CallInfoDO> calls(int count) {
        List<CallInfoDO> list = new ArrayList<>();
        for (long i = 1; i <= count; i++) {
            CallInfoDO call = new CallInfoDO();
            call.setId(i).setAnswerTime(new Date());
            list.add(call);
        }
        return list;
    }

    private QualitySampleItemDO item(Long id, Long inspectId) {
        return new QualitySampleItemDO().setId(id).setSampleId(1L).setCallId(3L)
                .setInspectId(inspectId).setStatus(0);
    }

    private QualityInspectDO inspect(Long id) {
        QualityInspectDO inspect = new QualityInspectDO();
        inspect.setId(id).setCallId(3L);
        inspect.setScoreService(18).setScoreBusiness(18).setScoreStandard(18)
                .setScoreEmotion(18).setScoreRecord(18);
        return inspect;
    }
}
