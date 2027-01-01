package com.itxinfei.callcenter.aster.dbs.entity.seat;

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
 * 坐席班次（模板，如「早班 09:00-18:00」）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_shift")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallShiftDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "班次ID")
    private Long id;

    @Schema(description = "班次名称")
    @NotBlank(message = "班次名称不能为空")
    private String name;

    @Schema(description = "开始时间，格式 HH:mm")
    @NotBlank(message = "开始时间不能为空")
    private String startTime;

    @Schema(description = "结束时间，格式 HH:mm；小于开始时间表示次日结束")
    @NotBlank(message = "结束时间不能为空")
    private String endTime;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
