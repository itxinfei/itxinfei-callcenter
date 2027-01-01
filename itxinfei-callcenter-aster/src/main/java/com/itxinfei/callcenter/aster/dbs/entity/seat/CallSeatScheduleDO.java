package com.itxinfei.callcenter.aster.dbs.entity.seat;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.time.LocalDate;

/**
 * 坐席排班：某坐席在某天上某个班次。
 * <p>同一坐席同一天只允许一条（库上有唯一键 tenant_code + seat_id + work_date）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_seat_schedule")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSeatScheduleDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "排班ID")
    private Long id;

    @Schema(description = "坐席ID")
    @NotNull(message = "坐席不能为空")
    private Long seatId;

    @Schema(description = "班次ID")
    @NotNull(message = "班次不能为空")
    private Long shiftId;

    @Schema(description = "排班日期 yyyy-MM-dd")
    @NotNull(message = "排班日期不能为空")
    private LocalDate workDate;

    @Schema(description = "备注")
    private String remark;
}
