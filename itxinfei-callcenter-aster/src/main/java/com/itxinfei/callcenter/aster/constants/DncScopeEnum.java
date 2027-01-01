package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 禁呼名单层级
 * <p>全局行的 {@code tenant_code} 固定为 {@link #GLOBAL_TENANT_CODE}，
 * SQL 层的自动租户过滤对全局行不生效，判定需在跳过租户过滤的上下文里显式查询（见 CallDncServiceImpl）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public enum DncScopeEnum {

    GLOBAL(1, "全局"),
    TENANT(2, "租户");

    /** 全局名单行的租户编码占位值（与 TenantConstant 保持同一字面量） */
    public static final String GLOBAL_TENANT_CODE = "GLOBAL";

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    DncScopeEnum(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }
}
