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
 * 号码池取号游标，轮询策略依赖它记录上次取到的号码
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_number_pool_cursor")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallNumberPoolCursorDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "号码池ID")
    private Long poolId;

    @Schema(description = "上次取到的号码ID")
    private Long lastNumberId;
}
