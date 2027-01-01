package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallShiftDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallSeatScheduleMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatScheduleDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatSchedulePageVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatScheduleQueryVO;
import com.itxinfei.callcenter.aster.service.ISeatScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 坐席排班服务实现。
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class CallSeatScheduleServiceImpl
        extends BaseServiceImpl<CallSeatScheduleMapper, CallSeatScheduleDO>
        implements ISeatScheduleService {

    private final CallSeatScheduleDao callSeatScheduleDao;
    private final CallSeatDao callSeatDao;
    private final CallShiftDao callShiftDao;

    @Override
    public Pg<SeatSchedulePageVO> page(SeatScheduleQueryVO query) {
        Pg<CallSeatScheduleDO> page = callSeatScheduleDao.page(query);
        List<CallSeatScheduleDO> rows = page.getList();
        if (rows.isEmpty()) {
            return Pg.of(page.getTotal(), List.of());
        }
        // 展示字段按当前页批量补：坐席名/工号/分机与班次名/时段，避免逐行查询
        List<Long> seatIds = rows.stream().map(CallSeatScheduleDO::getSeatId).distinct().toList();
        List<Long> shiftIds = rows.stream().map(CallSeatScheduleDO::getShiftId).distinct().toList();
        Map<Long, CallSeatDO> seats = callSeatDao.getMapper()
                .selectListByQuery(Wrappers.getQueryWrapper().in(CallSeatDO::getId, seatIds))
                .stream().collect(Collectors.toMap(CallSeatDO::getId, Function.identity(), (a, b) -> a));
        Map<Long, CallShiftDO> shifts = callShiftDao.getMapper()
                .selectListByQuery(Wrappers.getQueryWrapper().in(CallShiftDO::getId, shiftIds))
                .stream().collect(Collectors.toMap(CallShiftDO::getId, Function.identity(), (a, b) -> a));
        List<SeatSchedulePageVO> list = rows.stream().map(row -> toVO(row, seats, shifts)).toList();
        return Pg.of(page.getTotal(), list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallSeatScheduleDO schedule) {
        checkSeat(schedule);
        checkShift(schedule);
        CallcenterAssert.notTrue(callSeatScheduleDao.existsSeatDate(schedule.getSeatId(),
                        schedule.getWorkDate(), null), CallcenterError.Business, "该坐席当天已有排班");
        return save(schedule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSchedule(CallSeatScheduleDO schedule) {
        CallcenterAssert.notNull(schedule.getId(), CallcenterError.Business, "排班ID不能为空");
        CallcenterAssert.notNull(getById(schedule.getId()), CallcenterError.Business, "排班不存在");
        checkSeat(schedule);
        checkShift(schedule);
        CallcenterAssert.notTrue(callSeatScheduleDao.existsSeatDate(schedule.getSeatId(),
                        schedule.getWorkDate(), schedule.getId()), CallcenterError.Business, "该坐席当天已有排班");
        return updateById(schedule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "排班不存在");
        return removeById(id);
    }

    /**
     * 坐席必须存在且属于当前租户（租户条件由框架自动附加，查到不到即视为不存在）。
     */
    private void checkSeat(CallSeatScheduleDO schedule) {
        CallcenterAssert.notNull(schedule.getSeatId(), CallcenterError.Business, "坐席不能为空");
        CallcenterAssert.notNull(callSeatDao.getById(schedule.getSeatId()), CallcenterError.Business, "坐席不存在");
    }

    private void checkShift(CallSeatScheduleDO schedule) {
        CallcenterAssert.notNull(schedule.getShiftId(), CallcenterError.Business, "班次不能为空");
        CallShiftDO shift = callShiftDao.getById(schedule.getShiftId());
        CallcenterAssert.notNull(shift, CallcenterError.Business, "班次不存在");
        CallcenterAssert.isTrue(Boolean.TRUE.equals(shift.getEnabled()), CallcenterError.Business, "班次已停用，不能用于排班");
    }

    private SeatSchedulePageVO toVO(CallSeatScheduleDO row,
                                    Map<Long, CallSeatDO> seats,
                                    Map<Long, CallShiftDO> shifts) {
        SeatSchedulePageVO vo = new SeatSchedulePageVO();
        vo.setId(row.getId());
        vo.setWorkDate(row.getWorkDate());
        vo.setSeatId(row.getSeatId());
        vo.setShiftId(row.getShiftId());
        vo.setRemark(row.getRemark());
        CallSeatDO seat = seats.get(row.getSeatId());
        if (seat != null) {
            vo.setSeatName(seat.getName());
            vo.setSeatNo(seat.getSeatNo());
            vo.setExtension(seat.getExtension());
        }
        CallShiftDO shift = shifts.get(row.getShiftId());
        if (shift != null) {
            vo.setShiftName(shift.getName());
            vo.setStartTime(shift.getStartTime());
            vo.setEndTime(shift.getEndTime());
        }
        return vo;
    }
}
