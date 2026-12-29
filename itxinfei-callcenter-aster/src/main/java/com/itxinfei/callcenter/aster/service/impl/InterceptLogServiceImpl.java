package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.intercept.mapper.CallInterceptLogMapper;
import com.itxinfei.callcenter.aster.dbs.entity.intercept.CallInterceptLogDO;
import com.itxinfei.callcenter.aster.service.IInterceptLogService;
import com.itxinfei.callcenter.aster.service.guard.GuardContext;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;
import com.itxinfei.callcenter.aster.utils.PhoneUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;

/**
 * 外呼拦截记录服务实现
 *
 * @author itxinfei
 */
@Slf4j
@Service
public class InterceptLogServiceImpl extends BaseServiceImpl<CallInterceptLogMapper, CallInterceptLogDO>
        implements IInterceptLogService {

    @Override
    public void record(GuardContext context, GuardDecision decision) {
        if (decision.isAllowed()) {
            return;
        }
        try {
            CallInterceptLogDO row = new CallInterceptLogDO();
            // 逐行 set：父类 TenantEntity 的链式 setter 返回父类型，一路 chain 下来会丢子类方法
            row.setTenantCode(context.getTenantCode());
            row.setScene(context.getScene());
            row.setPhone(PhoneUtils.mask(context.getPhone()));
            row.setRuleType(decision.getRuleType());
            row.setRuleLevel(decision.getRuleLevel());
            row.setAllowed(Boolean.FALSE);
            row.setReason(decision.getReason());
            row.setOperator(context.getOperator());
            row.setTaskId(context.getTaskId());
            save(row);
        } catch (Exception e) {
            // 审计写入失败不能反过来把外呼拦死，只记日志
            log.error("[拦截记录] 写入失败 scene={} phone={} rule={}", context.getScene(),
                    PhoneUtils.mask(context.getPhone()), decision.getRuleType(), e);
        }
    }
}
