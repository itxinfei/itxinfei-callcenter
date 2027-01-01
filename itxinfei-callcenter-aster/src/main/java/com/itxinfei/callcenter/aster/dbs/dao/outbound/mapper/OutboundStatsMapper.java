package com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundPacingSampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskCountVO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.OutboundTaskResultCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

import java.util.List;

/**
 * 外呼号码量聚合。原生 SQL 不会被租户工厂改写，租户条件必须显式传。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface OutboundStatsMapper extends CallcenterBaseMapper<OutTaskCallDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Select("""
            SELECT task_id AS taskId,
                   COUNT(1) AS total,
                   SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END) AS waitCount,
                   SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) AS playedCount,
                   SUM(CASE WHEN status = 2 THEN 1 ELSE 0 END) AS playingCount
            FROM ivr_out_task_call
            WHERE delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            GROUP BY task_id
            """)
    List<OutboundTaskCountVO> countByTask(@Param("tenantCode") String tenantCode);

    /**
     * 预测拨号样本：任务最近 limit 条已出结果且能关联到通话记录的外呼，
     * 统计接通率与平均通话时长。用派生表先取样本再聚合，避免 LIMIT 被聚合吞掉。
     */
    @Select("""
            SELECT COUNT(1) AS sampleSize,
                   AVG(CASE WHEN s.call_result = 1000 THEN 1.0 ELSE 0.0 END) AS answerRate,
                   AVG(s.talk_seconds) AS avgTalkSeconds
              FROM (
                    SELECT t.call_result,
                           TIMESTAMPDIFF(SECOND, c.answer_time, c.hangup_time) AS talk_seconds
                      FROM ivr_out_task_call t
                      JOIN call_info c
                        ON c.linked_id = t.linked_id
                       AND c.type = 2
                       AND c.delete_time = 0
                     WHERE t.task_id = #{taskId}
                       AND t.call_result IS NOT NULL
                       AND t.linked_id IS NOT NULL
                     ORDER BY t.id DESC
                     LIMIT #{limit}
                   ) s
            """)
    OutboundPacingSampleVO pacingSample(@Param("taskId") Long taskId, @Param("limit") int limit);

    /**
     * 已拨打号码按挂断结果分组计数。call_result 为 NULL 的归入 -1（未出结果），
     * 保证各组之和恒等于 played，可与号码列表按结果筛选逐项对账。
     */
    @Select("""
            SELECT IFNULL(call_result, -1) AS callResult,
                   COUNT(1) AS `count`
              FROM ivr_out_task_call
             WHERE delete_time = 0
               AND task_id = #{taskId}
               AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
               AND status = 1
             GROUP BY call_result
             ORDER BY `count` DESC
            """)
    List<OutboundTaskResultCountVO> resultCount(@Param("taskId") Long taskId, @Param("tenantCode") String tenantCode);
}
