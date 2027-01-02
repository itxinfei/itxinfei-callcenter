package com.itxinfei.callcenter.aster.monitor.alert;

import com.itxinfei.callcenter.aster.config.CallcenterAlertProperties;
import com.itxinfei.callcenter.aster.internal.agi.config.AgiConfig;
import com.itxinfei.callcenter.aster.internal.ami.AmiHealth;
import com.itxinfei.callcenter.aster.realtime.QueueStatusRegistry;
import com.itxinfei.callcenter.aster.service.support.ChannelWatchdogScheduler;
import com.itxinfei.callcenter.aster.support.RecordUploadFailCounter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.asteriskjava.manager.ManagerConnectionState;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 采样器口径：六类指标都有样本、AGI 可用性按服务绑定状态判定（不再新建空连接探活）、
 * 悬挂通道按周期增量、开关只停判定不停采集。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertMetricsPollerTest {

    @Mock
    private AmiHealth amiHealth;
    @Mock
    private AgiConfig agiConfig;
    @Mock
    private QueueStatusRegistry queueStatusRegistry;
    @Mock
    private ChannelWatchdogScheduler watchdog;
    @Mock
    private RecordUploadFailCounter failCounter;
    @Mock
    private AlertDispatcher dispatcher;

    private final AlertStateStore stateStore = new AlertStateStore();

    private CallcenterAlertProperties props(boolean enabled) {
        CallcenterAlertProperties properties = new CallcenterAlertProperties();
        properties.setEnabled(enabled);
        // 把其余阈值抬到不可能命中，通知断言只由队列积压一个指标驱动
        properties.setHangingChannelsThreshold(10_000);
        properties.setDiskUsagePercentThreshold(1000D);
        properties.setRecordFailRatePercentThreshold(1000D);
        return properties;
    }

    private QueueStatusRegistry.Snapshot snapshot(int waiting) {
        Map<String, QueueStatusRegistry.QueueStat> rows = waiting == 0
                ? Map.of()
                : Map.of("q1", new QueueStatusRegistry.QueueStat("q1", waiting, 95));
        return new QueueStatusRegistry.Snapshot("2026-12-30 12:00:00", true, rows);
    }

    private void stubCommon(ManagerConnectionState state, long swept, double failRate) {
        when(amiHealth.currentState()).thenReturn(state);
        when(queueStatusRegistry.snapshot()).thenReturn(snapshot(30));
        when(watchdog.getSweptChannels()).thenReturn(swept);
        when(failCounter.todayFailRatePercent()).thenReturn(failRate);
        // 默认 AGI 在监听，避免该指标额外命中而干扰通知次数断言
        when(agiConfig.isAgiListening()).thenReturn(true);
    }

    private AlertMetricsPoller poller(CallcenterAlertProperties properties) {
        return new AlertMetricsPoller(amiHealth, queueStatusRegistry, watchdog, failCounter,
                agiConfig, properties, stateStore, dispatcher);
    }

    @Test
    void collectsAllSixMetricsWithAgiListening() {
        stubCommon(ManagerConnectionState.CONNECTED, 5L, 0.5D);

        List<AlertMetric.Sample> samples = poller(props(true)).collect();

        assertEquals(6, samples.size());
        assertTrue(samples.stream().anyMatch(s -> s.name().equals(AlertMetric.AMI_CONNECTED)));
        assertTrue(samples.stream().anyMatch(s -> s.name().equals(AlertMetric.AGI_REACHABLE)));
        assertTrue(samples.stream().anyMatch(s -> s.name().equals(AlertMetric.DISK_USAGE)));
        assertTrue(samples.stream().anyMatch(s -> s.name().equals(AlertMetric.RECORD_FAIL_RATE)));

        AlertMetric.Sample agi = samples.stream()
                .filter(s -> s.name().equals(AlertMetric.AGI_REACHABLE))
                .findFirst().orElseThrow();
        assertEquals(1D, agi.value(), "AGI 服务在监听，必须判为通");
        assertEquals(30D, samples.stream()
                .filter(s -> s.name().equals(AlertMetric.QUEUE_BACKLOG))
                .findFirst().orElseThrow().value());
    }

    @Test
    void agiNotListeningSampleBreaches() {
        stubCommon(ManagerConnectionState.CONNECTED, 5L, 0.5D);
        when(agiConfig.isAgiListening()).thenReturn(false);

        AlertMetric.Sample agi = poller(props(true)).collect().stream()
                .filter(s -> s.name().equals(AlertMetric.AGI_REACHABLE))
                .findFirst().orElseThrow();

        assertEquals(0D, agi.value());
        assertTrue(agi.breached(), "AGI 未在监听必须命中");
        assertTrue(agi.detail().contains("未在监听"));
    }

    @Test
    void amiDownSampleBreachesAndCarriesState() {
        stubCommon(ManagerConnectionState.DISCONNECTED, 5L, 0.5D);

        AlertMetric.Sample ami = poller(props(true)).collect().stream()
                .filter(s -> s.name().equals(AlertMetric.AMI_CONNECTED))
                .findFirst().orElseThrow();

        assertEquals(0D, ami.value());
        assertTrue(ami.breached(), "未连接必须命中");
        assertTrue(ami.detail().contains("DISCONNECTED"));
    }

    @Test
    void hangingChannelsAreCountedAsPeriodDeltaNotCumulative() {
        stubCommon(ManagerConnectionState.CONNECTED, 5L, 0.5D);
        AlertMetricsPoller poller = poller(props(true));

        poller.collect();
        when(watchdog.getSweptChannels()).thenReturn(7L);
        AlertMetric.Sample second = poller.collect().stream()
                .filter(s -> s.name().equals(AlertMetric.HANGING_CHANNELS))
                .findFirst().orElseThrow();

        assertEquals(2D, second.value(), "累计 5→7，本周期只该算 2");
    }

    @Test
    void disabledPollerStillCollectsButNeverDispatches() {
        stubCommon(ManagerConnectionState.CONNECTED, 5L, 0.5D);

        poller(props(false)).poll();

        verifyNoInteractions(dispatcher);
    }

    @Test
    void notifiesOnBreachAndAgainOnRecovery() {
        stubCommon(ManagerConnectionState.CONNECTED, 5L, 0.5D);
        AlertMetricsPoller poller = poller(props(true));

        poller.poll();
        verify(dispatcher, times(1)).dispatch(any(), eq(false));

        // 持续异常且未到最小间隔：不再发
        poller.poll();
        verify(dispatcher, times(1)).dispatch(any(), eq(false));

        // 恢复：发一条 recovered
        when(queueStatusRegistry.snapshot()).thenReturn(snapshot(0));
        poller.poll();
        verify(dispatcher, times(1)).dispatch(any(), eq(true));
    }
}
