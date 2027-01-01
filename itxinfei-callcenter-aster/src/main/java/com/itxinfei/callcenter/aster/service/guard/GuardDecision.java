package com.itxinfei.callcenter.aster.service.guard;

import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import lombok.Builder;
import lombok.Data;

/**
 * 外呼守卫判定结果。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
public class GuardDecision {

    /** 是否放行 */
    private boolean allowed;

    /** 命中规则：DNC / QUIET_PERIOD / BUDGET_STOP / RATE_LIMIT；放行为 null */
    private InterceptRuleEnum ruleType;

    /** 命中层级 GLOBAL / TENANT / OVERRIDE */
    private String ruleLevel;

    /** 判定说明，入库到拦截记录 */
    private String reason;

    public static GuardDecision allow() {
        return GuardDecision.builder().allowed(true).build();
    }

    public static GuardDecision block(InterceptRuleEnum ruleType, String ruleLevel, String reason) {
        return GuardDecision.builder().allowed(false).ruleType(ruleType).ruleLevel(ruleLevel).reason(reason).build();
    }
}
