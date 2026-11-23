package com.qidiangk.smart.aster.dbs.dao.seat;

import com.qidiangk.smart.aster.dbs.dao.seat.mapper.CallSeatMapper;
import com.qidiangk.smart.aster.dbs.entity.seat.CallSeatDO;
import com.qidiangk.smart.aster.pojo.vo.seat.SeatQueryVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

/**
 * 人工坐席 DAO
 *
 * @author 心飞
 */
@Repository
public class CallSeatDao extends JpowerServiceImpl<CallSeatMapper, CallSeatDO> {

    public Pg<CallSeatDO> page(SeatQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallSeatDO::getSeatNo, query.getSeatNo(), Fc.isNotBlank(query.getSeatNo()))
                .like(CallSeatDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .eq(CallSeatDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()))
                .eq(CallSeatDO::getSeatType, query.getSeatType(), !Fc.isNull(query.getSeatType()))
                .eq(CallSeatDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled())),
                CallSeatDO.class);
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
