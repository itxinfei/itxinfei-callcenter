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
 * 线路费率（B1）：按「线路 TRUNK / 号码 NUMBER」维度配置接通费、每分钟费率与取整口径。
 *
 * <p>起收秒数与取整秒数存库不硬编码；未匹配到费率时服务层回落 {@link com.itxinfei.callcenter.aster.service.support.BillingDurationCalculator} 默认值且不计费（避免乱扣）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_line_rate")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallLineRateDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "费率维度 TRUNK:线路 NUMBER:号码")
    private String dimension;

    @Schema(description = "维度对象ID：线路ID或号码ID")
    private Long targetId;

    @Schema(description = "接通费（分/通）")
    private Long connectFeeFen;

    @Schema(description = "每分钟费率（分/分钟）")
    private Long perMinuteFeeFen;

    @Schema(description = "起收秒数（不足按此计）")
    private Integer minSeconds;

    @Schema(description = "取整秒数（向上取整到此值的倍数）")
    private Integer roundSeconds;

    @Schema(description = "是否启用 0:停用 1:启用")
    private Boolean enabled;
}
