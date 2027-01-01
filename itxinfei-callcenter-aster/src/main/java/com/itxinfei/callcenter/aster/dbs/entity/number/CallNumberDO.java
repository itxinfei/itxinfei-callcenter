package com.itxinfei.callcenter.aster.dbs.entity.number;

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
import com.itxinfei.callcenter.aster.constants.NumberTypeEnum;

/**
 * 号码（主叫显号 / 被叫显号）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_number")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallNumberDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "号码ID")
    private Long id;

    @Schema(description = "电话号码")
    @NotBlank(message = "号码不能为空")
    private String phone;

    @Schema(description = "号码类型 1:主叫显号 2:被叫显号")
    private NumberTypeEnum type;

    @Schema(description = "归属地")
    private String area;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
