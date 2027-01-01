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
import com.itxinfei.callcenter.aster.constants.NumberPoolTypeEnum;

/**
 * 号码池
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_number_pool")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallNumberPoolDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "号码池ID")
    private Long id;

    @Schema(description = "号码池名称")
    @NotBlank(message = "号码池名称不能为空")
    private String name;

    @Schema(description = "取号策略 1:随机 2:轮询")
    private NumberPoolTypeEnum type;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
