package com.itxinfei.callcenter.aster.dbs.dao.trunk;

import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.constants.TrunkConnectTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.mapper.CallTrunkMapper;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 中继 DAO
 *
 * @author itxinfei
 */
@Repository
public class CallTrunkDao extends CallcenterCrudService<CallTrunkMapper, CallTrunkDO> {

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
