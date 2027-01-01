package com.itxinfei.callcenter.aster.dbs.dao.seat;

import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallSeatScheduleMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatScheduleDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatScheduleQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.time.LocalDate;
import java.util.List;

/**
 * 坐席排班 DAO。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallSeatScheduleDao extends CallcenterCrudService<CallSeatScheduleMapper, CallSeatScheduleDO> {

    public Pg<CallSeatScheduleDO> page(SeatScheduleQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .ge(CallSeatScheduleDO::getWorkDate, query.getWorkDateStart(), query.getWorkDateStart() != null)
                .le(CallSeatScheduleDO::getWorkDate, query.getWorkDateEnd(), query.getWorkDateEnd() != null)
                .eq(CallSeatScheduleDO::getSeatId, query.getSeatId(), query.getSeatId() != null)
                .eq(CallSeatScheduleDO::getShiftId, query.getShiftId(), query.getShiftId() != null)
                .orderBy(CallSeatScheduleDO::getWorkDate, false)
                .orderBy(CallSeatScheduleDO::getId, false),
                CallSeatScheduleDO.class);
    }

    /**
     * 同坐席同一天是否已有排班（excludeId 用于编辑时排除自身）。
     */
    public boolean existsSeatDate(Long seatId, LocalDate workDate, Long excludeId) {
        return getMapper().selectCountByQuery(Wrappers.getQueryWrapper()
                .eq(CallSeatScheduleDO::getSeatId, seatId)
                .eq(CallSeatScheduleDO::getWorkDate, workDate)
                .ne(CallSeatScheduleDO::getId, excludeId, excludeId != null)) > 0;
    }

    /**
     * 某坐席的全部排班（用于删除坐席前检查引用）。
     */
    public boolean existsBySeat(Long seatId) {
        return getMapper().selectCountByQuery(Wrappers.getQueryWrapper()
                .eq(CallSeatScheduleDO::getSeatId, seatId)) > 0;
    }

    /**
     * 某班次被引用的次数（用于删除班次前检查引用）。
     */
    public long countByShift(Long shiftId) {
        return getMapper().selectCountByQuery(Wrappers.getQueryWrapper()
                .eq(CallSeatScheduleDO::getShiftId, shiftId));
    }

    /**
     * 区间内的排班计划槽（含坐席展示字段与班次时段），供工时报表算计划时长。
     * <p>按排班日期闭区间过滤；跨天班次超出统计区间的部分由服务层裁剪。</p>
     */
    public List<SeatSchedulePageVO> listPlanSlots(LocalDate startDate, LocalDate endDate) {
        return getMapper().selectPlanByRange(startDate, endDate,
                TenantContextHolder.getTenantCode());
    }
}
