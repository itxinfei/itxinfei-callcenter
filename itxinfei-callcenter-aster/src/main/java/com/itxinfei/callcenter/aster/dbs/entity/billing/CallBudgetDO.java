package com.itxinfei.callcenter.aster.dbs.entity.billing;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 月度预算（B3）：按租户按月设上限，达预警阈值提示、达 100% 且允许停呼则拦外呼。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_budget")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallBudgetDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "预算月份 yyyy-MM")
    private String month;

    @Schema(description = "月度预算（分）")
    private Long budgetFen;

    @Schema(description = "预警阈值百分比")
    private Integer warnPercent;

    @Schema(description = "达 100% 是否停呼 0:仅提醒 1:停呼")
    private Boolean stopEnabled;
}
