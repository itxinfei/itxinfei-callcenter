package com.itxinfei.callcenter.aster.dbs.dao.quiet;

import com.itxinfei.callcenter.aster.dbs.dao.quiet.mapper.CallQuietPeriodMapper;
import com.itxinfei.callcenter.aster.dbs.entity.quiet.CallQuietPeriodDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 租户禁呼时段 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallQuietPeriodDao extends CallcenterCrudService<CallQuietPeriodMapper, CallQuietPeriodDO> {

    /**
     * 租户启用中的禁呼时段（可能多条）；无配置返回空列表，调用方按「未配置=不拦截」处理。
     * <p>定时任务线程没有租户上下文时自动过滤不生效，因此这里显式带上 tenant_code 条件。</p>
     */
    public List<CallQuietPeriodDO> listEnabled(String tenantCode) {
        if (Fc.isBlank(tenantCode)) {
            return List.of();
        }
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallQuietPeriodDO::getTenantCode, tenantCode)
                .eq(CallQuietPeriodDO::getEnabled, Boolean.TRUE));
    }
}
