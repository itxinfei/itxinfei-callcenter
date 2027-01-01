package com.itxinfei.callcenter.aster.dbs.dao.number;

import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallDidMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * DID DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallDidDao extends CallcenterCrudService<CallDidMapper, CallDidDO> {

    public Pg<CallDidDO> page(DidQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallDidDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallDidDO::getTrunkId, query.getTrunkId(), !Fc.isNull(query.getTrunkId()))
                .eq(CallDidDO::getRouteId, query.getRouteId(), !Fc.isNull(query.getRouteId()))
                .eq(CallDidDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallDidDO::getCreateTime, false),
                CallDidDO.class);
    }

    /**
     * 全局查 DID，不能只看当前租户；入站判定必须能发现「号码属于别的租户」并拒绝。
     */
    public CallDidDO getByPhoneGlobal(String phone) {
        if (Fc.isBlank(phone)) {
            return null;
        }
        return TenantManager.withoutTenantCondition(() -> super.getOne(
                Wrappers.getQueryWrapper().eq(CallDidDO::getPhone, phone.trim())));
    }

    /**
     * DID 是否已被占用；excludeId 用于编辑时排除自身。全局判重，不按租户过滤。
     */
    public boolean existsPhoneGlobal(String phone, Long excludeId) {
        if (Fc.isBlank(phone)) {
            return false;
        }
        var wrapper = Wrappers.getQueryWrapper().eq(CallDidDO::getPhone, phone.trim());
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallDidDO::getId, excludeId);
        }
        return TenantManager.withoutTenantCondition(() -> super.getOne(wrapper)) != null;
    }

    /**
     * 是否有 DID 绑定该中继，用于阻止删除仍在用的中继。
     * 必须全局查：平台超管代维其他租户时，当前租户过滤会漏掉目标租户的 DID。
     */
    public boolean existsByTrunk(Long trunkId) {
        return !Fc.isNull(trunkId) && TenantManager.withoutTenantCondition(() -> super.exists(
                Wrappers.getQueryWrapper().eq(CallDidDO::getTrunkId, trunkId)));
    }

    /**
     * 是否有 DID 绑定该路由，用于阻止删除仍在用的路由。全局查询原因同上。
     */
    public boolean existsByRoute(Long routeId) {
        return !Fc.isNull(routeId) && TenantManager.withoutTenantCondition(() -> super.exists(
                Wrappers.getQueryWrapper().eq(CallDidDO::getRouteId, routeId)));
    }
}
