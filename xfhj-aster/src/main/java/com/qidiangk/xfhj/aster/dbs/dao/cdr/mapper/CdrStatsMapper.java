package com.qidiangk.xfhj.aster.dbs.dao.cdr.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 通话概览统计，按时间区间在数据库侧聚合，避免把明细拉到内存再算
 *
 * @author 心飞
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
}
