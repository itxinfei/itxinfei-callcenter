package com.itxinfei.callcenter.aster.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 定时任务分布式锁（ShedLock + JDBC）。
 *
 * <p>多实例部署时，同一个 {@code @Scheduled} 任务只允许一个节点执行：ShedLock 在执行前抢锁，
 * 抢不到直接跳过本轮。锁记录在业务库的 {@code shedlock} 表，建表脚本
 * {@code sql/itxinfei-callcenter-db-shedlock-20261217.sql}（<b>新环境部署前需先执行该脚本</b>，
 * 项目未开启 spring.sql.init 自动初始化；表不存在时抢锁会抛异常）。</p>
 *
 * <p>除注解外，编程式用法见 {@code SeatStatusSyncListener#scanRound}
 * （{@link net.javacrumbs.shedlock.core.DefaultLockingTaskExecutor}，用于自建调度器的周期任务）。</p>
 *
 * <p>默认 {@code lockAtMostFor = PT10M}：正常情况任务结束即释放锁，该值只在节点崩溃时兜底，
 * 需大于任何任务的最长执行时间；周期短的任务（如外呼调度 5s）不要单独调小，避免提前释放导致重复执行。</p>
 *
 * <p><b>bean 命名</b>：本类与 {@code itxinfei-callcenter-log} 的 {@code ShedLockConfig} 同名。
 * boot 是全量扫描（{@code com.itxinfei.callcenter}），两个同名 {@code @Configuration} 会撞
 * {@code shedLockConfig} 这个默认 bean 名而启动失败（实测 {@code ConflictingBeanDefinitionException}）；
 * 两个 {@code LockProvider} 也会让 ShedLock 按类型注入时无法抉择。故这里显式命名并标
 * {@code @Primary}：聚合运行时用本侧这份，log 独立运行时用它自己那份，互不干扰。
 * （仓内同类先例：{@code CallRouteDao} 用 {@code @Repository("routeCallRouteDao")} 区分。）</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Configuration("asterShedLockConfig")
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class ShedLockConfig {

    @Bean
    @Primary
    public LockProvider asterLockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .withTableName("shedlock")
                        .build());
    }
}
