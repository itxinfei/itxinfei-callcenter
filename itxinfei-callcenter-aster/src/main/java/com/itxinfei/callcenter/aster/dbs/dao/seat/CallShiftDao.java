package com.itxinfei.callcenter.aster.dbs.dao.seat;

import com.itxinfei.callcenter.aster.dbs.dao.seat.mapper.CallShiftMapper;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallShiftDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ShiftQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 坐席班次 DAO。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallShiftDao extends CallcenterCrudService<CallShiftMapper, CallShiftDO> {

    public Pg<CallShiftDO> page(ShiftQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallShiftDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .eq(CallShiftDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallShiftDO::getCreateTime, false),
                CallShiftDO.class);
    }

    /**
     * 启用中的班次，供排班下拉选择。
     */
    public List<CallShiftDO> listEnabled() {
        return getMapper().selectListByQuery(Wrappers.getQueryWrapper()
                .eq(CallShiftDO::getEnabled, Boolean.TRUE)
                .orderBy(CallShiftDO::getCreateTime, true));
    }

    /**
     * 租户内班次名称是否已存在（excludeId 用于编辑时排除自身）。
     */
    public boolean existsName(String name, Long excludeId) {
        return getMapper().selectCountByQuery(Wrappers.getQueryWrapper()
                .eq(CallShiftDO::getName, name)
                .ne(CallShiftDO::getId, excludeId, excludeId != null)) > 0;
    }
}
