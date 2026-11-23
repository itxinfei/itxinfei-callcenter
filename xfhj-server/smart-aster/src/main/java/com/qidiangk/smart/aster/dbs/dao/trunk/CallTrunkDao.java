package com.qidiangk.smart.aster.dbs.dao.trunk;

import com.mybatisflex.core.tenant.TenantManager;
import com.qidiangk.smart.aster.constants.TrunkConnectTypeEnum;
import com.qidiangk.smart.aster.constants.TrunkTypeEnum;
import com.qidiangk.smart.aster.dbs.dao.trunk.mapper.CallTrunkMapper;
import com.qidiangk.smart.aster.dbs.entity.trunk.CallTrunkDO;
import com.qidiangk.smart.aster.pojo.vo.trunk.TrunkQueryVO;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;

/**
 * 中继 DAO
 *
 * @author 心飞
 */
@Repository
public class CallTrunkDao extends JpowerServiceImpl<CallTrunkMapper, CallTrunkDO> {

    public Pg<CallTrunkDO> page(TrunkQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallTrunkDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .like(CallTrunkDO::getHost, query.getHost(), Fc.isNotBlank(query.getHost()))
                .eq(CallTrunkDO::getTrunkType, TrunkTypeEnum.of(query.getTrunkType()), !Fc.isNull(query.getTrunkType()))
                .eq(CallTrunkDO::getConnectType, TrunkConnectTypeEnum.of(query.getConnectType()),
                        !Fc.isNull(query.getConnectType()))
                .eq(CallTrunkDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallTrunkDO::getCreateTime, false),
                CallTrunkDO.class);
    }

    public boolean existsName(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallTrunkDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallTrunkDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * IP 对接时对端地址不能重复：同一来源 IP 在 PJSIP 里只能识别到一个端点。
     * 必须全局判重，否则两个租户建同一 host 会让 identify 命中随机端点。
     */
    public boolean existsHost(String host, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper()
                .eq(CallTrunkDO::getHost, host)
                .eq(CallTrunkDO::getConnectType, TrunkConnectTypeEnum.IP);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallTrunkDO::getId, excludeId);
        }
        return TenantManager.withoutTenantCondition(() -> super.getOne(wrapper)) != null;
    }

    /**
     * 账号认证的账号不能重复，否则 PJSIP 无法按用户名识别端点。认证账号全局唯一。
     */
    public boolean existsAuthUsername(String username, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper()
                .eq(CallTrunkDO::getAuthUsername, username)
                .eq(CallTrunkDO::getConnectType, TrunkConnectTypeEnum.AUTH);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallTrunkDO::getId, excludeId);
        }
        return TenantManager.withoutTenantCondition(() -> super.getOne(wrapper)) != null;
    }

    public List<CallTrunkDO> listEnabled() {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallTrunkDO::getEnabled, Boolean.TRUE)
                .orderBy(CallTrunkDO::getName, true));
    }
}
