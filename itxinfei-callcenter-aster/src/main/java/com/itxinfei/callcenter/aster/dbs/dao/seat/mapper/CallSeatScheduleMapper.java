package com.itxinfei.callcenter.aster.dbs.dao.seat.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 坐席排班 Mapper。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallSeatScheduleMapper extends CallcenterBaseMapper<CallSeatScheduleDO> {

    /**
     * 区间内的排班计划槽：一次 join 出坐席展示字段与班次时段，供工时报表算「计划时长」。
     *
     * <p>只取启用坐席与未删除班次；区间按排班日期闭区间过滤，跨天班次与统计区间的裁剪由服务层完成。</p>
     */
    @Select("""
            SELECT sc.seat_id       AS seatId,
                   s.seat_no        AS seatNo,
                   s.name           AS seatName,
                   s.extension     AS extension,
                   sc.work_date     AS workDate,
                   sh.start_time    AS startTime,
                   sh.end_time      AS endTime
            FROM call_seat_schedule sc
            JOIN call_seat s  ON s.id = sc.seat_id AND s.delete_time = 0 AND s.enabled = 1
            JOIN call_shift sh ON sh.id = sc.shift_id AND sh.delete_time = 0
            WHERE sc.delete_time = 0
              AND sc.work_date BETWEEN #{startDate} AND #{endDate}
              AND (#{tenantCode} IS NULL OR sc.tenant_code = #{tenantCode})
            ORDER BY sc.seat_id, sc.work_date
            """)
    List<SeatSchedulePageVO> selectPlanByRange(@Param("startDate") LocalDate startDate,
                                               @Param("endDate") LocalDate endDate,
                                               @Param("tenantCode") String tenantCode);
}
