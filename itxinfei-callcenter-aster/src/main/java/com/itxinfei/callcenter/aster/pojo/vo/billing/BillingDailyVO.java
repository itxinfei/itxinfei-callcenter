package com.itxinfei.callcenter.aster.pojo.vo.billing;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

/**
 * 日终账单视图（B2）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "日终账单")
public class BillingDailyVO {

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

    @Schema(description = "计费总秒数")
    private Long billableSeconds;

    @Schema(description = "金额（分）")
    private Long amountFen;

    @Schema(description = "最近一次重算时间")
    private String recalculatedAt;
}
