package com.itxinfei.callcenter.aster.dbs.dao.outbound.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 外呼任务全字段更新：可清空周末时段、重呼状态等配置。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface OutboundTaskAdminMapper extends CallcenterBaseMapper<OutTaskDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Update("""
            UPDATE ivr_out_task SET
                name = #{task.name},
                priorities = #{task.priorities},
                rest_seconds = #{task.restSeconds},
                start_way = #{task.startWay.value},
                start_date = #{task.startDate,jdbcType=DATE},
                times = #{timesText,jdbcType=VARCHAR},
                weeks = #{weeksText,jdbcType=VARCHAR},
                is_weekend = #{task.isWeekend},
                weekend_times = #{weekendTimesText,jdbcType=VARCHAR},
                robot_num = #{task.robotNum},
                pacing_enabled = #{task.pacingEnabled},
                agent_route_id = #{task.agentRouteId,jdbcType=BIGINT},
                line_id = #{task.lineId},
                is_re_call = #{task.isReCall},
                re_call_status = #{reCallStatusText,jdbcType=VARCHAR},
                re_call_policy = #{reCallPolicyText,jdbcType=VARCHAR},
                re_call_num = #{task.reCallNum,jdbcType=INTEGER},
                re_call_minutes = #{task.reCallMinutes,jdbcType=INTEGER},
                is_duplicates = #{task.isDuplicates},
                status = #{task.status.status},
                auto_started = #{task.autoStarted}
            WHERE id = #{task.id} AND delete_time = 0
            """)
    int updateAllFields(@Param("task") OutTaskDO task,
                        @Param("timesText") String timesText,
                        @Param("weeksText") String weeksText,
                        @Param("weekendTimesText") String weekendTimesText,
                        @Param("reCallStatusText") String reCallStatusText,
                        @Param("reCallPolicyText") String reCallPolicyText);
}
