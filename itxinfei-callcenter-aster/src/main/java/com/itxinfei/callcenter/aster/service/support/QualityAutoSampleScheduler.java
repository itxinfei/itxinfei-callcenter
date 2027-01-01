package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.callcenter.aster.service.IQualitySampleService;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

/**
 * 每日自动抽检定时任务。
 *
 * <p>凌晨按质检设置的比例生成「昨日」抽检任务并异步执行；同一天重复触发由任务名去重。
 * 开关与比例在「录音质检 → 质检设置」里配置，默认关——不开不影响原有手动抽检。</p>
 *
 * <p>执行放在 {@code taskExecutor} 里异步跑：逐条自动质检可能持续数分钟，
 * 不能占住调度线程影响其它定时任务。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class QualityAutoSampleScheduler {

    private final IQualitySampleService qualitySampleService;
    private final ThreadPoolTaskExecutor taskExecutor;

    public QualityAutoSampleScheduler(IQualitySampleService qualitySampleService,
                                      @Qualifier("taskExecutor") ThreadPoolTaskExecutor taskExecutor) {
        this.qualitySampleService = qualitySampleService;
        this.taskExecutor = taskExecutor;
    }

    /**
     * 每天 02:30 触发（可用 itxinfei-callcenter.quality.auto-sample.cron 覆盖）；首次部署不会立刻补跑历史。
     */
    @Scheduled(cron = "${itxinfei-callcenter.quality.auto-sample.cron:0 30 2 * * ?}")
    @SchedulerLock(name = "QualityAutoSampleScheduler#autoSample")
    public void autoSample() {
        try {
            QualitySampleDO sample = qualitySampleService.autoSampleDaily();
            if (sample == null) {
                return;
            }
            log.info("[抽检] 定时自动生成抽检任务 id={}, name={}", sample.getId(), sample.getName());
            taskExecutor.execute(() -> {
                try {
                    qualitySampleService.run(sample.getId());
                } catch (Exception e) {
                    log.error("[抽检] 自动抽检执行异常 sampleId={}", sample.getId(), e);
                }
            });
        } catch (Exception e) {
            log.error("[抽检] 自动抽检触发异常", e);
        }
    }
}
