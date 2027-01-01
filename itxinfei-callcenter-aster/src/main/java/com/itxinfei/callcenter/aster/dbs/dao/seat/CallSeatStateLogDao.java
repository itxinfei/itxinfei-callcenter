package com.itxinfei.callcenter.aster.dbs.dao.seat;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallSeatStateLogMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatStateLogDO;
import org.springframework.stereotype.Repository;
import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 坐席状态流水 DAO：埋点写入与工时聚合。
 *
 * <p>写入不走实体更新（流水段只新增 + 回写结束时刻），读侧按区间裁剪聚合，
 * 所以这里只包两层语义：开段 / 关段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallSeatStateLogDao extends CallcenterCrudService<CallSeatStateLogMapper, CallSeatStateLogDO> {

    /**
     * 状态变更开新段：先把该坐席未结束的段收尾，再写入新段。
     * from 与 to 相同视为重复事件，不产生新段（通话中扫描每 4 秒一次，同状态会反复触发）。
     */
    public void openSegment(CallSeatDO seat, Integer fromStatus, LocalDateTime now) {
        Integer toStatus = seat.getStatus() == null ? SeatStatusEnum.OFFLINE.getValue() : seat.getStatus().getValue();
        if (Objects.equals(fromStatus, toStatus)) {
            return;
        }
        String tenantCode = seat.getTenantCode() == null ? "000000" : seat.getTenantCode();
        TenantManager.withoutTenantCondition(() -> {
            CallSeatStateLogDO open = getOne(Wrappers.getQueryWrapper()
                    .eq(CallSeatStateLogDO::getSeatId, seat.getId())
                    .isNull(CallSeatStateLogDO::getEndTime)
                    .orderBy(CallSeatStateLogDO::getBeginTime).desc()
                    .limit(1));
            if (open != null && !Objects.equals(open.getStatus(), toStatus)) {
                open.setEndTime(now);
                open.setDurationSeconds((int) Math.max(0L, Duration.between(open.getBeginTime(), now).getSeconds()));
                updateById(open);
            }
            // tenantCode 是父类字段：链式到它会退回父类型，单独赋值
            CallSeatStateLogDO row = new CallSeatStateLogDO()
                    .setSeatId(seat.getId())
                    .setSeatNo(seat.getSeatNo())
                    .setStatus(toStatus)
                    .setBeginTime(now);
            row.setTenantCode(tenantCode);
            getMapper().insert(row);
        });
    }

    /** 进程启动对账：残留的未关闭段统一在启动时刻收尾 */
    public int closeAllOpenSegments(LocalDateTime now) {
        return TenantManager.withoutTenantCondition(() -> getMapper().closeAllOpenSegments(now));
    }

    /** 按区间聚合坐席工时，只含在线时长大于 0 的启用坐席 */
    public List<Map<String, Object>> selectSeatWorktime(LocalDateTime start, LocalDateTime finish, String tenantCode) {
        return getMapper().selectSeatWorktime(start, finish, Fc.isBlank(tenantCode) ? null : tenantCode);
    }
}
