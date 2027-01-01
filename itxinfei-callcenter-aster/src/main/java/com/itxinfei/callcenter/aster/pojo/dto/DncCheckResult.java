package com.itxinfei.callcenter.aster.pojo.dto;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 禁呼判定结果（C2 三层：人工覆盖 &gt; 全局名单 &gt; 租户名单）
 * <p>{@code blocked=true} 表示本次外呼应被拦截；{@code ruleLevel} 说明命中的层级，
 * 供拦截记录与运营排查使用。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Accessors(chain = true)
public class DncCheckResult {

    /** 命中层级：GLOBAL / TENANT / OVERRIDE；放行时为 null */
    private String ruleLevel;

    /** 是否拦截 */
    private boolean blocked;

    /** 判定说明（命中来源、名单备注等） */
    private String reason;

    public static DncCheckResult allow() {
        return new DncCheckResult().setBlocked(false);
    }

    public static DncCheckResult block(String ruleLevel, String reason) {
        return new DncCheckResult().setBlocked(true).setRuleLevel(ruleLevel).setReason(reason);
    }
}
