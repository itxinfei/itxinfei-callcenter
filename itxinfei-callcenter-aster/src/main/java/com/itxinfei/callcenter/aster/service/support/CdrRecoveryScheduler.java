package com.itxinfei.callcenter.aster.service.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * CDR 回捞定时任务。
 *
 * <p>默认每 5 分钟扫一次最近 10 分钟的 Asterisk cdr，补 AGI 漏落库的通话主段与转接段；
 * 窗口、间隔、开关见 {@code itxinfei-callcenter.cdr-recovery.*}。单实例部署，多实例时同一批缺单会被各实例重复扫描，
 * 判重键（call_info.linked_id / call_transfer_info.unique_id）保证幂等，最坏是多花一次查询。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CdrRecoveryScheduler {

    private final CdrRecoveryService cdrRecoveryService;

    @Value("${itxinfei-callcenter.cdr-recovery.enabled:true}")
    private boolean enabled;

    /**
     * 定时回捞。首次延迟 90 秒，等数据库连接池与多租户上下文就绪。
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.cdr-recovery.fixed-delay-ms:300000}",
            initialDelayString = "${itxinfei-callcenter.cdr-recovery.initial-delay-ms:90000}")
    @SchedulerLock(name = "CdrRecoveryScheduler#recover")
    public void recover() {
        if (!enabled) {
            return;
        }
        try {
            cdrRecoveryService.recover();
        } catch (Exception e) {
            log.error("[CdrRecovery] 回捞任务异常", e);
        }
    }
}
