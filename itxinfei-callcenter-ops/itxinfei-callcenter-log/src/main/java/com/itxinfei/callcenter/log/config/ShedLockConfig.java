package com.itxinfei.callcenter.log.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 定时任务分布式锁（ShedLock + JDBC），与 aster 侧同一套口径。
 *
 * <p>背景（docs/75 §四.5 挂账技术债）：{@code LoginLogCleanTask} 此前无锁，多实例部署时每个节点
 * 都会执行同一条 DELETE。这里接入 ShedLock，抢不到锁的节点直接跳过本轮。</p>
 *
 * <p>锁记录在业务库的 {@code shedlock} 表，建表脚本
 * {@code sql/itxinfei-callcenter-db-shedlock-20261217.sql}（新环境部署前需先执行，项目未开启
 * spring.sql.init 自动初始化；表不存在时抢锁会抛异常）。</p>
 *
 * <p>默认 {@code lockAtMostFor = PT10M}：任务正常结束即释放，该值只在节点崩溃时兜底。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class ShedLockConfig {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .withTableName("shedlock")
                        .build());
    }
}
