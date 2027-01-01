package com.itxinfei.callcenter.aster.dbs.dao.queue.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * SLA 报表聚合，按时间区间在数据库侧算，避免把事件流水拉进内存再统计。
 *
 * <p>统一口径：先把 {@code call_queue_event} 按「同一通电话 + 同一个队列」折叠成一次进队，
 * 有 leave 且没有 abandon 记接通，等待时长取 join→leave 的时间差；abandon 记放弃，
 * 放弃等待取事件自带的 holdtime。服务水平固定 20 秒线。</p>
 *
 * <p>租户与软删条件显式写在 SQL 里（手写 SQL 不走 MP 拦截器），与 {@code CdrStatsMapper} 保持一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface SlaStatsMapper {

    /**
     * 总览指标。没有数据时返回一行全 0，不会返回 null。
     */
    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN has_leave = 1 AND has_abandon = 0 THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN has_abandon = 1 THEN 1 ELSE 0 END), 0) AS abandoned,
                   COALESCE(SUM(CASE WHEN has_leave = 1 AND has_abandon = 0 AND wait_seconds <= 20
                                     THEN 1 ELSE 0 END), 0) AS sla_answered,
                   COALESCE(AVG(CASE WHEN has_leave = 1 AND has_abandon = 0 THEN wait_seconds END), 0) AS avg_wait,
                   COALESCE(AVG(CASE WHEN has_abandon = 1 THEN abandon_wait END), 0) AS avg_abandon
            FROM (
                SELECT call_id, queue_name,
                       MAX(CASE WHEN event_type = 'join' THEN 1 ELSE 0 END) AS has_join,
                       MAX(CASE WHEN event_type = 'leave' THEN 1 ELSE 0 END) AS has_leave,
                       MAX(CASE WHEN event_type = 'abandon' THEN 1 ELSE 0 END) AS has_abandon,
                       TIMESTAMPDIFF(SECOND,
                               MIN(CASE WHEN event_type = 'join' THEN create_time END),
                               MIN(CASE WHEN event_type = 'leave' THEN create_time END)) AS wait_seconds,
                       MAX(CASE WHEN event_type = 'abandon' THEN wait_seconds END) AS abandon_wait
                FROM call_queue_event
                WHERE create_time >= #{start} AND create_time < #{end}
                  AND delete_time = 0
                  AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
                  AND (#{queueName} IS NULL OR queue_name = #{queueName})
                GROUP BY call_id, queue_name
            ) t
            """)
    Map<String, Object> selectOverview(@Param("start") Date start,
                                       @Param("end") Date end,
                                       @Param("tenantCode") String tenantCode,
                                       @Param("queueName") String queueName);

    /**
     * 半小时趋势：slot = HOUR × 2 + FLOOR(MINUTE / 30)，得 0—47 槽位；只返回有进队的槽，没命中的由上层补 0。
     * <p>跨天查询时同一槽位是多日合并值（与既有小时口径一致），看逐日趋势请按单天查。</p>
     */
    @Select("""
            SELECT HOUR(join_time) * 2 + FLOOR(MINUTE(join_time) / 30) AS h,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN has_leave = 1 AND has_abandon = 0 THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN has_abandon = 1 THEN 1 ELSE 0 END), 0) AS abandoned,
                   COALESCE(SUM(CASE WHEN has_leave = 1 AND has_abandon = 0 AND wait_seconds <= 20
                                     THEN 1 ELSE 0 END), 0) AS sla_answered
            FROM (
                SELECT call_id, queue_name,
                       MIN(CASE WHEN event_type = 'join' THEN create_time END) AS join_time,
                       MAX(CASE WHEN event_type = 'leave' THEN 1 ELSE 0 END) AS has_leave,
                       MAX(CASE WHEN event_type = 'abandon' THEN 1 ELSE 0 END) AS has_abandon,
                       TIMESTAMPDIFF(SECOND,
                               MIN(CASE WHEN event_type = 'join' THEN create_time END),
                               MIN(CASE WHEN event_type = 'leave' THEN create_time END)) AS wait_seconds
                FROM call_queue_event
                WHERE create_time >= #{start} AND create_time < #{end}
                  AND delete_time = 0
                  AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
                  AND (#{queueName} IS NULL OR queue_name = #{queueName})
                GROUP BY call_id, queue_name
            ) t
            GROUP BY h
            ORDER BY h
            """)
    List<Map<String, Object>> selectHalfHourly(@Param("start") Date start,
                                               @Param("end") Date end,
                                               @Param("tenantCode") String tenantCode,
                                               @Param("queueName") String queueName);

    /**
     * 队列维度明细，按进队量倒序，最多 limit 行。
     */
    @Select("""
            SELECT queue_name,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN has_leave = 1 AND has_abandon = 0 THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN has_abandon = 1 THEN 1 ELSE 0 END), 0) AS abandoned,
                   COALESCE(SUM(CASE WHEN has_leave = 1 AND has_abandon = 0 AND wait_seconds <= 20
                                     THEN 1 ELSE 0 END), 0) AS sla_answered,
                   COALESCE(AVG(CASE WHEN has_leave = 1 AND has_abandon = 0 THEN wait_seconds END), 0) AS avg_wait
            FROM (
                SELECT call_id, queue_name,
                       MAX(CASE WHEN event_type = 'leave' THEN 1 ELSE 0 END) AS has_leave,
                       MAX(CASE WHEN event_type = 'abandon' THEN 1 ELSE 0 END) AS has_abandon,
                       TIMESTAMPDIFF(SECOND,
                               MIN(CASE WHEN event_type = 'join' THEN create_time END),
                               MIN(CASE WHEN event_type = 'leave' THEN create_time END)) AS wait_seconds
                FROM call_queue_event
                WHERE create_time >= #{start} AND create_time < #{end}
                  AND delete_time = 0
                  AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
                  AND (#{queueName} IS NULL OR queue_name = #{queueName})
                GROUP BY call_id, queue_name
            ) t
            GROUP BY queue_name
            ORDER BY total DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> selectQueueRows(@Param("start") Date start,
                                              @Param("end") Date end,
                                              @Param("tenantCode") String tenantCode,
                                              @Param("queueName") String queueName,
                                              @Param("limit") int limit);
}
