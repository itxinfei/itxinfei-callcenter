package com.itxinfei.callcenter.aster.dbs.dao.number;

import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 号码 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallNumberDao extends CallcenterCrudService<CallNumberMapper, CallNumberDO> {

    public Pg<CallNumberDO> page(NumberQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallNumberDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallNumberDO::getType, query.getType(), !Fc.isNull(query.getType()))
                .eq(CallNumberDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallNumberDO::getCreateTime, false),
                CallNumberDO.class);
    }

    /**
     * 号码是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsPhone(String phone, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallNumberDO::getPhone, phone);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallNumberDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }
}
