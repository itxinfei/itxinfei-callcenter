package com.itxinfei.callcenter.aster.dbs.dao.number;

import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberPoolMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 号码池 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallNumberPoolDao extends CallcenterCrudService<CallNumberPoolMapper, CallNumberPoolDO> {

    public Pg<CallNumberPoolDO> page(NumberPoolQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallNumberPoolDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .eq(CallNumberPoolDO::getType, query.getType(), !Fc.isNull(query.getType()))
                .eq(CallNumberPoolDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallNumberPoolDO::getCreateTime, false),
                CallNumberPoolDO.class);
    }

    /**
     * 名称是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsName(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallNumberPoolDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallNumberPoolDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    public List<CallNumberPoolDO> listEnabled() {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallNumberPoolDO::getEnabled, Boolean.TRUE)
                .orderBy(CallNumberPoolDO::getName, true));
    }
}
