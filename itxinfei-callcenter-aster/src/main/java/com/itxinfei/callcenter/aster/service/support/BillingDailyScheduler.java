package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.service.billing.IBillDailyService;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * 日终计费汇总（B2）。
 *
 * <p>每天凌晨对「昨日」呼出通话按租户+线路聚合成账单行并幂等落库；重跑同一天不产生重复行。
 * 聚合可能扫全量当日通话，执行放在 {@code taskExecutor} 里异步跑，避免占住调度线程。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class BillingDailyScheduler {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final IBillDailyService billDailyService;
    private final ThreadPoolTaskExecutor taskExecutor;

    public BillingDailyScheduler(IBillDailyService billDailyService,
                                 @Qualifier("taskExecutor") ThreadPoolTaskExecutor taskExecutor) {
        this.billDailyService = billDailyService;
        this.taskExecutor = taskExecutor;
    }

    /**
     * 每天 01:20 触发（可用 itxinfei-callcenter.billing.daily-cron 覆盖）；
     * 首次部署不会补跑历史，只从次日起产生账单。
     */
    @Scheduled(cron = "${itxinfei-callcenter.billing.daily-cron:0 20 1 * * ?}")
    @SchedulerLock(name = "BillingDailyScheduler#dailySettle")
    public void dailySettle() {
        LocalDate billDate = LocalDate.now(ZONE).minusDays(1);
        taskExecutor.execute(() -> {
            try {
                List<CallBillDailyDO> rows = billDailyService.aggregate(billDate);
                if (rows.isEmpty()) {
                    log.info("[计费] 日终汇总无数据：billDate={}", billDate);
                    return;
                }
                int affected = billDailyService.saveAll(rows);
                log.info("[计费] 日终汇总完成：billDate={}, 维度行={}, 落库={}", billDate, rows.size(), affected);
            } catch (Exception e) {
                log.error("[计费] 日终汇总异常：billDate={}", billDate, e);
            }
        });
    }
}
