package com.itxinfei.callcenter.aster.dbs.dao.intercept;

import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.aster.dbs.dao.intercept.mapper.CallInterceptLogMapper;
import com.itxinfei.callcenter.aster.dbs.entity.intercept.CallInterceptLogDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 外呼拦截记录 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallInterceptLogDao extends CallcenterCrudService<CallInterceptLogMapper, CallInterceptLogDO> {

    /**
     * 租户某场景下命中指定规则的记录数（审计与运营报表用）。
     */
    public long countBy(String tenantCode, String scene, InterceptRuleEnum ruleType, LocalDateTime since) {
        return super.count(Wrappers.getQueryWrapper()
                .eq(CallInterceptLogDO::getTenantCode, tenantCode)
                .eq(CallInterceptLogDO::getScene, scene)
                .eq(CallInterceptLogDO::getRuleType, ruleType)
                .ge(CallInterceptLogDO::getCreateTime, since));
    }

    /**
     * 最近的拦截记录（排查用）。
     */
    public List<CallInterceptLogDO> listRecent(String tenantCode, int limit) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallInterceptLogDO::getTenantCode, tenantCode)
                .orderBy(CallInterceptLogDO::getCreateTime, false)
                .limit(limit));
    }
}
