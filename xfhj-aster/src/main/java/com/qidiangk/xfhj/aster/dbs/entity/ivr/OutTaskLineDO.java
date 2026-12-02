package com.qidiangk.xfhj.aster.dbs.entity.ivr;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.qidiangk.xfhj.platform.dbs.entity.TenantEntity;

/**
 * 外呼任务-线路池。同一任务可配置多条外呼线路，调度器按顺序轮换发起，降低单线高频封停风险。
 *
 * @author 心飞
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
}
