package com.itxinfei.xfhj.aster.dbs.dao.dnc;

import com.itxinfei.xfhj.aster.dbs.dao.dnc.mapper.CallDncMapper;
import com.itxinfei.xfhj.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.xfhj.aster.pojo.vo.dnc.DncQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.platform.dbs.page.PaginationContext;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.platform.rsp.Pg;
import com.itxinfei.xfhj.platform.util.Fc;

/**
 * 禁呼名单 DAO
 *
 * @author 心飞
 */
@Repository
public class CallDncDao extends JpowerServiceImpl<CallDncMapper, CallDncDO> {

    public Pg<CallDncDO> page(DncQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallDncDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallDncDO::getSource, query.getSource(), !Fc.isNull(query.getSource()))
                .eq(CallDncDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallDncDO::getCreateTime, false),
                CallDncDO.class);
    }

    /**
     * 号码是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsPhone(String phone, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallDncDO::getPhone, phone);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallDncDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 命中校验专用：只看启用中的名单，停用的号码不拦截外呼
     */
    public boolean existsEnabledPhone(String phone) {
        return super.getOne(Wrappers.getQueryWrapper()
                .eq(CallDncDO::getPhone, phone)
                .eq(CallDncDO::getEnabled, Boolean.TRUE)) != null;
    }
}
