package com.itxinfei.callcenter.aster.dbs.dao.dnc;

import com.itxinfei.callcenter.aster.dbs.dao.dnc.mapper.CallDncOverrideMapper;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncOverrideDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncOverrideQueryVO;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 禁呼例外（白名单覆盖）DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallDncOverrideDao extends CallcenterCrudService<CallDncOverrideMapper, CallDncOverrideDO> {

    /**
     * 号码当前生效的例外记录：到期时间未到的，或永久性（无到期时间）；
     * 结果按到期时间倒序，单次例外排在最前。条件显式带 tenant_code——调度线程无租户上下文时自动过滤不生效。
     */
    public List<CallDncOverrideDO> listActive(String tenantCode, String phone) {
        if (Fc.isBlank(tenantCode) || Fc.isBlank(phone)) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallDncOverrideDO::getTenantCode, tenantCode)
                .eq(CallDncOverrideDO::getPhone, phone)
                .and((java.util.function.Consumer<QueryWrapper>) w -> w
                        .isNull(CallDncOverrideDO::getExpireTime)
                        .or((java.util.function.Consumer<QueryWrapper>) q ->
                                q.ge(CallDncOverrideDO::getExpireTime, now)))
                .orderBy(CallDncOverrideDO::getExpireTime, false));
    }

    /**
     * 单次例外消费掉：逻辑删除该行，下一次外呼重新按全局/租户名单判定。
     * <p>不做物理删除，保留操作痕迹；拦截证据统一记在 call_intercept_log。</p>
     */
    public boolean consume(Long id) {
        return removeById(id);
    }

    /**
     * 管理端分页：当前租户的覆盖记录，按创建时间倒序。
     * <p>条件显式带 tenant_code——调度线程无租户上下文时，自动租户过滤不生效会跨租户漏数据
     * （与 {@link #listActive} 同口径）。已消费的「单次」行是逻辑删除，查询自动排除。</p>
     */
    public Pg<CallDncOverrideDO> page(DncOverrideQueryVO query, String tenantCode) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .eq(CallDncOverrideDO::getTenantCode, tenantCode)
                .like(CallDncOverrideDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallDncOverrideDO::getMode, query.getMode(), Fc.isNotBlank(query.getMode()))
                .eq(CallDncOverrideDO::getEffect, query.getEffect(), Fc.isNotBlank(query.getEffect()))
                .orderBy(CallDncOverrideDO::getCreateTime, false),
                CallDncOverrideDO.class);
    }
}
