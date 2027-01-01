package com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 通话概览统计，按时间区间在数据库侧聚合，避免把明细拉到内存再算
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CdrStatsMapper {

    /**
     * 统计指定区间内的通话量。租户与软删条件由框架拦截器补，SQL 不重复拼。
     */
    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN type = 1 THEN 1 ELSE 0 END), 0) AS inbound,
                   COALESCE(SUM(CASE WHEN type = 2 THEN 1 ELSE 0 END), 0) AS outbound,
                   COALESCE(SUM(CASE WHEN type = 3 THEN 1 ELSE 0 END), 0) AS inner_call,
                   COALESCE(SUM(CASE WHEN type = 1 AND is_transfer = 0 AND answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS ai,
                   COALESCE(SUM(CASE WHEN is_transfer = 1 THEN 1 ELSE 0 END), 0) AS transferred,
                   COALESCE(AVG(CASE WHEN answer_time IS NOT NULL AND hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, answer_time, hangup_time) END), 0) AS avg_duration
            FROM call_info
            WHERE call_time >= #{start} AND call_time < #{end}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            """)
    Map<String, Object> selectStats(@Param("start") Date start,
                                    @Param("end") Date end,
                                    @Param("tenantCode") String tenantCode);

    /**
     * AI 与人工服务占比：以已接听为分母，拆 AI 独立完成、转人工、其他三桶。
     * <p>口径与 {@link #selectStats} 的 ai/transferred 完全一致，只是把字段取全供占比页使用。</p>
     */
    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN type = 1 AND is_transfer = 0 AND answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS ai,
                   COALESCE(SUM(CASE WHEN is_transfer = 1 THEN 1 ELSE 0 END), 0) AS transferred
            FROM call_info
            WHERE call_time >= #{start} AND call_time < #{end}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            """)
    Map<String, Object> selectAiShare(@Param("start") Date start,
                                      @Param("end") Date end,
                                      @Param("tenantCode") String tenantCode);

    /**
     * 按小时桶统计通话量，只返回有通话的小时，没命中的小时由上层补 0。
     */
    @Select("""
            SELECT HOUR(call_time) AS h,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered
            FROM call_info
            WHERE call_time >= #{start} AND call_time < #{end}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            GROUP BY h
            ORDER BY h
            """)
    List<Map<String, Object>> selectHourly(@Param("start") Date start,
                                           @Param("end") Date end,
                                           @Param("tenantCode") String tenantCode);

    /**
     * 按半小时桶统计通话量，只返回有通话的半小时，没命中的由上层补 0。
     * <p>slot = 小时×2 + 分钟/30，取值 0—47；服务量波动看整点会被抹平，排班与趋势看半小时更准。</p>
     */
    @Select("""
            SELECT FLOOR(HOUR(call_time) * 2 + MINUTE(call_time) / 30) AS slot,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered
            FROM call_info
            WHERE call_time >= #{start} AND call_time < #{end}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            GROUP BY slot
            ORDER BY slot
            """)
    List<Map<String, Object>> selectHalfHourly(@Param("start") Date start,
                                              @Param("end") Date end,
                                              @Param("tenantCode") String tenantCode);

    /**
     * 坐席维度统计：按最后处理分机聚合。空分机（IVR 未转人工、呼出未落地）单列一行。
     */
    @Select("""
            SELECT COALESCE(NULLIF(extension, ''), '(未分配)') AS dim_key,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN answer_time IS NULL THEN 1 ELSE 0 END), 0) AS missed,
                   COALESCE(SUM(CASE WHEN type = 1 THEN 1 ELSE 0 END), 0) AS inbound,
                   COALESCE(SUM(CASE WHEN type = 2 THEN 1 ELSE 0 END), 0) AS outbound,
                   COALESCE(SUM(CASE WHEN is_transfer = 1 THEN 1 ELSE 0 END), 0) AS transferred,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL AND hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, answer_time, hangup_time) ELSE 0 END), 0) AS talk_seconds,
                   COALESCE(AVG(CASE WHEN answer_time IS NOT NULL AND hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, answer_time, hangup_time) END), 0) AS avg_seconds
            FROM call_info
            WHERE call_time >= #{start} AND call_time < #{end}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            GROUP BY dim_key
            ORDER BY total DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> selectSeatReport(@Param("start") Date start,
                                               @Param("end") Date end,
                                               @Param("tenantCode") String tenantCode,
                                               @Param("limit") int limit);

    /**
     * 线路维度统计：按中继线路聚合，空线路单列一行。
     */
    @Select("""
            SELECT COALESCE(NULLIF(channel_line, ''), '(未走中继)') AS dim_key,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN answer_time IS NULL THEN 1 ELSE 0 END), 0) AS missed,
                   COALESCE(SUM(CASE WHEN type = 1 THEN 1 ELSE 0 END), 0) AS inbound,
                   COALESCE(SUM(CASE WHEN type = 2 THEN 1 ELSE 0 END), 0) AS outbound,
                   COALESCE(SUM(CASE WHEN is_transfer = 1 THEN 1 ELSE 0 END), 0) AS transferred,
                   COALESCE(SUM(CASE WHEN answer_time IS NOT NULL AND hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, answer_time, hangup_time) ELSE 0 END), 0) AS talk_seconds,
                   COALESCE(AVG(CASE WHEN answer_time IS NOT NULL AND hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, answer_time, hangup_time) END), 0) AS avg_seconds
            FROM call_info
            WHERE call_time >= #{start} AND call_time < #{end}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            GROUP BY dim_key
            ORDER BY total DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> selectLineReport(@Param("start") Date start,
                                               @Param("end") Date end,
                                               @Param("tenantCode") String tenantCode,
                                               @Param("limit") int limit);

    /**
     * 队列维度统计：按转接腿上的队列聚合（一次转接算一条），空队列单列一行。
     * <p>
     * 队列信息只在 {@code call_transfer_info.queue} 有落库（电话接通即为 AI 服务，不先进队列），
     * 所以这里统计的是「转人工进入队列」的转接次数，不是整通电话数，看板上要按腿解读。
     */
    @Select("""
            SELECT COALESCE(NULLIF(t.queue, ''), '(未指定队列)') AS dim_key,
                   COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN t.answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS answered,
                   COALESCE(SUM(CASE WHEN t.answer_time IS NULL THEN 1 ELSE 0 END), 0) AS missed,
                   COALESCE(SUM(CASE WHEN ci.type = 1 THEN 1 ELSE 0 END), 0) AS inbound,
                   COALESCE(SUM(CASE WHEN ci.type = 2 THEN 1 ELSE 0 END), 0) AS outbound,
                   COALESCE(SUM(CASE WHEN t.answer_time IS NOT NULL THEN 1 ELSE 0 END), 0) AS transferred,
                   COALESCE(SUM(CASE WHEN t.answer_time IS NOT NULL AND t.hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, t.answer_time, t.hangup_time) ELSE 0 END), 0) AS talk_seconds,
                   COALESCE(AVG(CASE WHEN t.answer_time IS NOT NULL AND t.hangup_time IS NOT NULL
                                     THEN TIMESTAMPDIFF(SECOND, t.answer_time, t.hangup_time) END), 0) AS avg_seconds
            FROM call_transfer_info t
            INNER JOIN call_info ci ON ci.id = t.call_info_id
            WHERE ci.call_time >= #{start} AND ci.call_time < #{end}
              AND ci.delete_time = 0
              AND t.delete_time = 0
              AND (#{tenantCode} IS NULL OR ci.tenant_code = #{tenantCode})
            GROUP BY dim_key
            ORDER BY total DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> selectQueueReport(@Param("start") Date start,
                                                @Param("end") Date end,
                                                @Param("tenantCode") String tenantCode,
                                                @Param("limit") int limit);
}
