package com.itxinfei.callcenter.aster.monitor.alert;

import com.itxinfei.callcenter.aster.config.CallcenterAlertProperties;
import com.itxinfei.callcenter.aster.internal.agi.config.AgiConfig;
import com.itxinfei.callcenter.aster.internal.ami.AmiHealth;
import com.itxinfei.callcenter.aster.realtime.QueueStatusRegistry;
import com.itxinfei.callcenter.aster.service.support.ChannelWatchdogScheduler;
import com.itxinfei.callcenter.aster.support.RecordUploadFailCounter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.asteriskjava.manager.ManagerConnectionState;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 告警指标采样 + 判定 + 通知。
 *
 * <p>每 {@code interval-ms} 采一轮（多实例靠 ShedLock 串行）。采到的样本先过阈值，
 * 再进 {@link AlertStateStore} 判「要不要发」，最后由 {@link AlertDispatcher} 双通道发出。
 * 采集与通知解耦：采集永远执行（关掉 enabled 只停判定），这样排查时仍有数据可看。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertMetricsPoller {

    private final AmiHealth amiHealth;
    private final QueueStatusRegistry queueStatusRegistry;
    private final ChannelWatchdogScheduler watchdog;
    private final RecordUploadFailCounter failCounter;
    private final AgiConfig agiConfig;
    private final CallcenterAlertProperties properties;
    private final AlertStateStore stateStore;
    private final AlertDispatcher dispatcher;

    /** 上一轮累计回收数，用于把累计值换算成「本周期增量」 */
    private final AtomicLong lastSweptChannels = new AtomicLong();

    /**
     * 定时采样入口。返回 void，异常一律吞掉——定时任务不能因单个指标采集失败而中断整轮。
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.alert.interval-ms:60000}",
            initialDelayString = "${itxinfei-callcenter.alert.initial-delay-ms:120000}")
    @SchedulerLock(name = "AlertMetricsPoller#poll")
    public void poll() {
        List<AlertMetric.Sample> samples;
        try {
            samples = collect();
        } catch (Exception e) {
            log.error("[告警] 指标采集异常，本轮跳过", e);
            return;
        }
        if (!properties.isEnabled()) {
            log.debug("[告警] 已停用，仅采集不判定");
            return;
        }
        long now = System.currentTimeMillis();
        long minIntervalMs = Math.max(0L, properties.getMinIntervalSeconds()) * 1000L;
        for (AlertMetric.Sample sample : samples) {
            try {
                AlertStateStore.Decision decision = stateStore.evaluate(
                        sample.name(), sample.breached(), now, minIntervalMs);
                if (decision.shouldNotify()) {
                    dispatcher.dispatch(sample, decision.recovered());
                }
            } catch (Exception e) {
                log.error("[告警] 指标判定/通知异常==>>metric={}", sample.name(), e);
            }
        }
    }

    /**
     * 采集全部指标。抽成包级可见方法便于单测直接调，不必等定时触发。
     */
    public List<AlertMetric.Sample> collect() {
        List<AlertMetric.Sample> samples = new ArrayList<>();

        ManagerConnectionState state = amiHealth.currentState();
        boolean connected = state == ManagerConnectionState.CONNECTED;
        samples.add(new AlertMetric.Sample(AlertMetric.AMI_CONNECTED,
                connected ? 1D : 0D, 1D, true, "state=" + state));

        boolean agiUp = agiConfig.isAgiListening();
        samples.add(new AlertMetric.Sample(AlertMetric.AGI_REACHABLE,
                agiUp ? 1D : 0D, 1D, true, agiUp ? "AGI 服务监听中" : "AGI 服务未在监听"));

        QueueStatusRegistry.Snapshot snapshot = queueStatusRegistry.snapshot();
        samples.add(new AlertMetric.Sample(AlertMetric.QUEUE_BACKLOG,
                snapshot.totalWaiting(), properties.getQueueBacklogThreshold(), false,
                snapshot.collected() ? "快照生成于 " + snapshot.generatedAt() : "队列采集未开启或尚未收齐一轮"));

        long swept = watchdog.getSweptChannels();
        long previous = lastSweptChannels.get();
        lastSweptChannels.set(swept);
        samples.add(new AlertMetric.Sample(AlertMetric.HANGING_CHANNELS,
                Math.max(0L, swept - previous), properties.getHangingChannelsThreshold(), false,
                "本周期新回收"));

        samples.add(new AlertMetric.Sample(AlertMetric.DISK_USAGE,
                diskUsagePercent(), properties.getDiskUsagePercentThreshold(), false,
                "各挂载点取最大"));

        samples.add(new AlertMetric.Sample(AlertMetric.RECORD_FAIL_RATE,
                failCounter.todayFailRatePercent(), properties.getRecordFailRatePercentThreshold(), false,
                "当日失败／（失败＋成功）"));

        return samples;
    }

    /**
     * 磁盘用量百分比：遍历所有挂载点取最大值。取不到（无盘/异常）返回 -1，按未命中处理。
     */
    private double diskUsagePercent() {
        double max = -1D;
        File[] roots = File.listRoots();
        if (roots == null) {
            return -1D;
        }
        for (File root : roots) {
            long total = root.getTotalSpace();
            if (total <= 0L) {
                continue;
            }
            long free = root.getFreeSpace();
            double usedPercent = (total - free) * 100.0 / total;
            max = Math.max(max, usedPercent);
        }
        return max;
    }
}
