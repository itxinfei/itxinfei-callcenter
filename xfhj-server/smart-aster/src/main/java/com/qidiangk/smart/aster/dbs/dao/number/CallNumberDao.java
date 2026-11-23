package com.qidiangk.smart.aster.dbs.dao.number;

import com.qidiangk.smart.aster.dbs.dao.number.mapper.CallNumberMapper;
import com.qidiangk.smart.aster.dbs.entity.number.CallNumberDO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberQueryVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

/**
 * 号码 DAO
 *
 * @author 心飞
 */
@Repository
public class CallNumberDao extends JpowerServiceImpl<CallNumberMapper, CallNumberDO> {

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
