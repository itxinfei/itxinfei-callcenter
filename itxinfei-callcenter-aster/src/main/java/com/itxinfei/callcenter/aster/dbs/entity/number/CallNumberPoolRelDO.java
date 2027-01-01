package com.itxinfei.callcenter.aster.dbs.entity.number;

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
 * 号码池-号码关系
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_number_pool_rel")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallNumberPoolRelDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "号码池ID")
    private Long poolId;

    @Schema(description = "号码ID")
    private Long numberId;

    @Schema(description = "权重，随机策略下生效")
    private Integer weight;
}
