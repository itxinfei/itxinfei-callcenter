package com.itxinfei.callcenter.aster.pojo.vo.billing;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 月度预算视图（B3）：预算、已花费、占用百分比与状态。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "月度预算")
public class BillingBudgetVO {

    @Schema(description = "月份 yyyy-MM")
    private String month;

    @Schema(description = "预算（分），未配置为 0")
    private Long budgetFen;

    @Schema(description = "已花费（分），读不到为 -1")
    private Long spentFen;

    @Schema(description = "占用百分比（0~100，超支可 >100；无预算为 0）")
    private Integer usedPercent;

    @Schema(description = "预警阈值百分比")
    private Integer warnPercent;

    @Schema(description = "达 100% 是否停呼 0:仅提醒 1:停呼")
    private Boolean stopEnabled;

    @Schema(description = "状态 OK/WARN/STOP")
    private String status;
}
