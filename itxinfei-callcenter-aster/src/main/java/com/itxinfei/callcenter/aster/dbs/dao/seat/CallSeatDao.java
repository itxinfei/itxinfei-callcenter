package com.itxinfei.callcenter.aster.dbs.dao.seat;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.constants.SeatTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallSeatMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 人工坐席 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallSeatDao extends CallcenterCrudService<CallSeatMapper, CallSeatDO> {

    public Pg<CallSeatDO> page(SeatQueryVO query) {
        // 前端和接口返回都用数字码，这里转成枚举，避免 Spring 按枚举名绑定导致 406
        SeatStatusEnum status = SeatStatusEnum.valueOf(query.getStatus());
        SeatTypeEnum seatType = SeatTypeEnum.valueOf(query.getSeatType());
        SeatStatusEnum excludedStatus = Boolean.TRUE.equals(query.getOnlineOnly()) ? SeatStatusEnum.OFFLINE : null;
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallSeatDO::getSeatNo, query.getSeatNo(), Fc.isNotBlank(query.getSeatNo()))
                .like(CallSeatDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .eq(CallSeatDO::getStatus, status, status != null)
                .ne(CallSeatDO::getStatus, excludedStatus, excludedStatus != null)
                .eq(CallSeatDO::getSeatType, seatType, seatType != null)
                .eq(CallSeatDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled())),
                CallSeatDO.class);
    }

    /**
     * 解除坐席与系统用户的绑定（显式置 NULL）
     */
    public boolean clearUserId(Long id, String tenantCode) {
        return getMapper().clearUserId(id, tenantCode) > 0;
    }

    /**
     * 绑定坐席与系统用户
     */
    public boolean bindUserId(Long id, Long userId, String tenantCode) {
        return getMapper().bindUserId(id, userId, tenantCode) > 0;
    }

    /**
     * 系统用户绑定的坐席。一个用户理论上可以绑多个坐席（比如分机轮换），所以是列表。
     */
    public java.util.List<CallSeatDO> listByUserId(Long userId) {
        if (Fc.isNull(userId)) {
            return java.util.Collections.emptyList();
        }
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallSeatDO::getUserId, userId)
                .eq(CallSeatDO::getEnabled, true));
    }

    /**
     * 工号是否已在同一租户存在；excludeId 用于编辑时排除自身
     */
    public boolean existsSeatNo(String seatNo, Long excludeId, String tenantCode) {
        var wrapper = Wrappers.getQueryWrapper()
                .eq(CallSeatDO::getSeatNo, seatNo)
                .eq(CallSeatDO::getTenantCode, tenantCode, Fc.isNotBlank(tenantCode));
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallSeatDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 分机号是否已被同一租户的其他坐席占用。
     * <p>
     * 逻辑分机号只在租户内唯一，跨租户允许同号；Asterisk 物理端点由 endpoint_id 保证全局唯一。
     *
     * @param extension  租户内逻辑分机号
     * @param excludeId  编辑时排除自身
     * @param tenantCode 租户编码
     */
    public boolean existsExtension(String extension, Long excludeId, String tenantCode) {
        var wrapper = Wrappers.getQueryWrapper()
                .eq(CallSeatDO::getExtension, extension)
                .eq(CallSeatDO::getTenantCode, tenantCode, Fc.isNotBlank(tenantCode));
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallSeatDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }
}
