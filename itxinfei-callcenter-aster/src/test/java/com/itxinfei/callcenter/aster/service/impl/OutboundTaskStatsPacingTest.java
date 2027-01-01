package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskCallDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskDao;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskLineDao;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundStatsMapper;
import com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper.OutboundTaskAdminMapper;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPacingSampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskStatsVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

/**
 * stats 的预测并发展示口径：与调度器 resolveRobotNum 保持一致——
 * 任务级开关显式关掉时直接展示固定并发，不再套 PacingPlanner 公式。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class OutboundTaskStatsPacingTest {

    @Mock
    private OutTaskCallDao outTaskCallDao;
    @Mock
    private OutTaskDao outTaskDao;
    @Mock
    private CallTrunkDao callTrunkDao;
    @Mock
    private CallRouteDao callRouteDao;
    @Mock
    private CallDncDao callDncDao;
    @Mock
    private OutboundStatsMapper outboundStatsMapper;
    @Mock
    private OutboundTaskAdminMapper outboundTaskAdminMapper;
    @Mock
    private OutTaskLineDao outTaskLineDao;

    @Spy
    @InjectMocks
    private OutboundTaskServiceImpl service;

    private void prepare(Long taskId, Boolean taskSwitch) {
        OutTaskDO task = new OutTaskDO();
        task.setId(taskId);
        task.setRobotNum(8);
        task.setRestSeconds(0);
        task.setPacingEnabled(taskSwitch);
        doReturn(task).when(service).detail(taskId);

        when(outboundStatsMapper.countByTask(any())).thenReturn(List.of());
        when(outboundStatsMapper.resultCount(eq(taskId), any())).thenReturn(List.of());
        OutboundPacingSampleVO sample = new OutboundPacingSampleVO();
        sample.setSampleSize(20);
        sample.setAnswerRate(0.5);
        sample.setAvgTalkSeconds(30);
        when(outboundStatsMapper.pacingSample(eq(taskId), anyInt())).thenReturn(sample);
    }

    @Test
    void globalOn_taskSwitchOff_showsFixedRobotNum() {
        ReflectionTestUtils.setField(service, "pacingEnabled", true);
        ReflectionTestUtils.setField(service, "pacingTargetHourly", 30);
        ReflectionTestUtils.setField(service, "pacingMinConcurrency", 1);
        ReflectionTestUtils.setField(service, "pacingSampleLimit", 50);
        prepare(1L, false);

        OutboundTaskStatsVO stats = service.stats(1L);

        assertFalse(stats.getTaskPacingEnabled());
        // 同样本下公式值应为 1（ceil(8*30/3600/0.5)），关闭后必须回落固定 8
        assertEquals(8, stats.getPlannedConcurrency());
    }

    @Test
    void globalOn_taskSwitchNull_stillUsesFormula() {
        ReflectionTestUtils.setField(service, "pacingEnabled", true);
        ReflectionTestUtils.setField(service, "pacingTargetHourly", 30);
        ReflectionTestUtils.setField(service, "pacingMinConcurrency", 1);
        ReflectionTestUtils.setField(service, "pacingSampleLimit", 50);
        prepare(2L, null);

        OutboundTaskStatsVO stats = service.stats(2L);

        assertEquals(1, stats.getPlannedConcurrency());
    }
}
