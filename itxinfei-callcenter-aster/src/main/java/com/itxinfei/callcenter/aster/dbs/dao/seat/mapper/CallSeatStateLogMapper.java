package com.itxinfei.callcenter.aster.dbs.dao.seat.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatStateLogDO;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 坐席状态流水 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallSeatStateLogMapper extends CallcenterBaseMapper<CallSeatStateLogDO> {

    /**
     * 按坐席聚合指定区间的工时：在线 / 通话 / 示忙 / 空闲时长。
     *
     * <p>以 call_seat 为基表左连接流水段：跨区间边界的段按区间裁剪
     * （{@code GREATEST/LEAST}），仍未关闭的段按区间末尾收尾，避免 NULL 无限延长。
     * 只返回有在线时长的启用坐席（整天离线的不进工时报表）。</p>
     *
     * <p>占用率不在这里算：分母口径由服务层统一（通话 + 示忙）/ 在线。</p>
     */
    @Select("""
            SELECT s.id AS seat_id,
                   s.seat_no AS seat_no,
                   s.name AS name,
                   s.extension AS extension,
                   COALESCE(SUM(CASE WHEN l.status <> 0 THEN
                           TIMESTAMPDIFF(SECOND, GREATEST(l.begin_time, #{start}), LEAST(COALESCE(l.end_time, #{finish}), #{finish}))
                       END), 0) AS online_seconds,
                   COALESCE(SUM(CASE WHEN l.status = 2 THEN
                           TIMESTAMPDIFF(SECOND, GREATEST(l.begin_time, #{start}), LEAST(COALESCE(l.end_time, #{finish}), #{finish}))
                       END), 0) AS talk_seconds,
                   COALESCE(SUM(CASE WHEN l.status IN (3, 4) THEN
                           TIMESTAMPDIFF(SECOND, GREATEST(l.begin_time, #{start}), LEAST(COALESCE(l.end_time, #{finish}), #{finish}))
                       END), 0) AS busy_seconds,
                   COALESCE(SUM(CASE WHEN l.status = 1 THEN
                           TIMESTAMPDIFF(SECOND, GREATEST(l.begin_time, #{start}), LEAST(COALESCE(l.end_time, #{finish}), #{finish}))
                       END), 0) AS idle_seconds
            FROM call_seat s
            LEFT JOIN call_seat_state_log l
                   ON l.seat_id = s.id
                  AND l.begin_time < #{finish}
                  AND (l.end_time IS NULL OR l.end_time > #{start})
                  AND l.delete_time = 0
            WHERE s.delete_time = 0
              AND s.enabled = 1
              AND (#{tenantCode} IS NULL OR s.tenant_code = #{tenantCode})
            GROUP BY s.id, s.seat_no, s.name, s.extension
            HAVING online_seconds > 0
            ORDER BY online_seconds DESC
            """)
    List<Map<String, Object>> selectSeatWorktime(@Param("start") LocalDateTime start,
                                                 @Param("finish") LocalDateTime finish,
                                                 @Param("tenantCode") String tenantCode);

    /** 进程启动对账：把所有未关闭段在给定时刻收尾，避免跨进程残留段把工时算飞 */
    @Update("""
            UPDATE call_seat_state_log
               SET end_time = #{now},
                   duration_seconds = GREATEST(0, TIMESTAMPDIFF(SECOND, begin_time, #{now}))
             WHERE end_time IS NULL
            """)
    int closeAllOpenSegments(@Param("now") LocalDateTime now);
}
