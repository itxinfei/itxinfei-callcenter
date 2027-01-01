package com.itxinfei.callcenter.aster.pojo.vo.billing;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 费率视图（B1）。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "费率")
public class BillingRateVO {

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "维度 TRUNK:线路 NUMBER:号码")
    private String dimension;

    @Schema(description = "维度对象ID")
    private Long targetId;

    @Schema(description = "接通费（分/通）")
    private Long connectFeeFen;

    @Schema(description = "每分钟费率（分/分钟）")
    private Long perMinuteFeeFen;

    @Schema(description = "起收秒数")
    private Integer minSeconds;

    @Schema(description = "取整秒数")
    private Integer roundSeconds;

    @Schema(description = "是否启用 0:停用 1:启用")
    private Boolean enabled;
}
