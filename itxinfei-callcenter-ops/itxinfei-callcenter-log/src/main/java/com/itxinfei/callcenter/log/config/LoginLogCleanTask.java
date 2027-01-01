package com.itxinfei.callcenter.log.config;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.log.properties.LoginLogCleanProperties;
import com.itxinfei.callcenter.log.service.LoginLogService;

import java.time.LocalDateTime;

/**
 * 登录日志 180 天清理定时任务。
 *
 * <p>只删库内行：审计文件由 logback-audit.xml 按 {@code historyDay=180} 滚动，两条留存口径一致。</p>
 *
 * <p>并发说明：itxinfei-callcenter-log 未启用 ShedLock（与 aster 不同），依赖单实例部署；
 * 若将来水平扩容，此任务需先补分布式锁，否则多实例会重复执行同一条 DELETE。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@AllArgsConstructor
public class LoginLogCleanTask {

    private final LoginLogService loginLogService;
    private final LoginLogCleanProperties properties;

    @Scheduled(cron = "${itxinfei-callcenter.log.login-clean.cron:0 30 3 * * ?}", zone = "GMT+8")
    public void clean() {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            int rows = loginLogService.deleteExpired(LocalDateTime.now(), properties.getRetentionDays());
            if (rows > 0) {
                log.info("[登录日志清理] 已删除 {} 天前的登录记录 {} 行", properties.getRetentionDays(), rows);
            }
        } catch (Exception e) {
            // 清理失败不能影响正常业务，下一轮还会再跑
            log.error("[登录日志清理] 执行失败：{}", e.getMessage(), e);
        }
    }
}
