package com.itxinfei.callcenter.aster.constants;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 计费维度（B1/B2）：按线路或按号码分别核算成本。
 *
 * <p>{@code code} 与库中 {@code dimension} 列一致（TRUNK / NUMBER），服务层一律用本枚举，不裸写字符串。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@AllArgsConstructor
@Getter
public enum BillingDimensionEnum {

    /** 按中继线路核算 */
    TRUNK("TRUNK", "线路"),

    /** 按外呼号码池核算 */
    NUMBER("NUMBER", "号码");

    private final String code;
    private final String name;
}
