package com.itxinfei.callcenter.aster.dbs.entity.ivr;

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
 * 外呼任务-线路池。同一任务可配置多条外呼线路，调度器按顺序轮换发起，降低单线高频封停风险。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "ivr_out_task_line")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class OutTaskLineDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "外呼任务ID")
    private Long taskId;

    @Schema(description = "外呼线路端点标识 trunk_*")
    private String lineId;

    /**
     * 该线路允许的最大并发路数；为空表示不限。
     * <p>调度器按线路池轮换发起时，某条中继自身容量往往只有几路，
     * 不配上限会把一条小线打满、其他线路闲置。</p>
     */
    @Schema(description = "该线路最大并发路数，空为不限")
    private Integer maxConcurrent;
}
