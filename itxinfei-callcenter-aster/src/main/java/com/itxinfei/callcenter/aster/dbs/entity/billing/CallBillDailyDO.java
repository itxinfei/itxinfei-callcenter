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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 日终账单（B2）：按天、按维度（线路/号码）汇总通话数、实际秒数、计费秒数与金额。
 *
 * <p>重算口径：调度器按 (租户, 日期, 维度, 对象) 唯一键覆盖更新，保证可重复执行不产生脏行。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_bill_daily")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallBillDailyDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "账单日期")
    private LocalDate billDate;

    @Schema(description = "维度 TRUNK:线路 NUMBER:号码")
    private String dimension;

    @Schema(description = "维度对象ID")
    private Long targetId;

    @Schema(description = "通话数")
    private Integer callCount;

    @Schema(description = "实际通话总秒数")
    private Long totalSeconds;

    @Schema(description = "计费总秒数（已按取整规则）")
    private Long billableSeconds;

    @Schema(description = "金额（分）")
    private Long amountFen;

    @Schema(description = "最近一次重算时间")
    private LocalDateTime recalculatedAt;
}
