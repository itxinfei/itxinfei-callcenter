package com.itxinfei.callcenter.aster.constants;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 月度预算状态（B3）：按已花费金额占预算比例判定。
 *
 * <p>读不到预算或账单（服务异常）时按 {@link #OK} 处理——记账故障不阻断外呼主流程，
 * 属有意取舍；预算拦截要生效需先保证费率、账单链路正常。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@AllArgsConstructor
@Getter
public enum BudgetStatusEnum {

    /** 未达预警线 */
    OK("OK", "正常"),

    /** 达到预警阈值（默认 80%），仅提示不拦 */
    WARN("WARN", "预警"),

    /** 达 100% 且预算行允许停呼 */
    STOP("STOP", "预算耗尽停呼");

    private final String code;
    private final String label;
}
