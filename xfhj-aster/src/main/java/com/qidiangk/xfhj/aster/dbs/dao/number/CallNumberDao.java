package com.qidiangk.xfhj.aster.dbs.dao.number;

import com.qidiangk.xfhj.aster.dbs.dao.number.mapper.CallNumberMapper;
import com.qidiangk.xfhj.aster.dbs.entity.number.CallNumberDO;
import com.qidiangk.xfhj.aster.pojo.vo.number.NumberQueryVO;
import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.platform.dbs.page.PaginationContext;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;
import com.qidiangk.xfhj.platform.rsp.Pg;
import com.qidiangk.xfhj.platform.util.Fc;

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
