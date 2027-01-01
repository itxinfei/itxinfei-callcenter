package com.itxinfei.callcenter.aster.dbs.entity.quiet;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

/**
 * 租户禁呼时段（C1）
 * <p>起点晚于终点视为跨零点区间，判定复用 {@code TimeRangeUtil.isInTimeRange}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_quiet_period")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallQuietPeriodDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "时段起点，HH:mm 或 HH:mm:ss")
    @NotBlank(message = "起点不能为空")
    private String startTime;

    @Schema(description = "时段终点，HH:mm 或 HH:mm:ss；起点晚于终点视为跨零点")
    @NotBlank(message = "终点不能为空")
    private String endTime;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
