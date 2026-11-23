package com.qidiangk.smart.aster.dbs.entity.seat;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import com.qidiangk.smart.aster.constants.SeatStatusEnum;
import com.qidiangk.smart.aster.constants.SeatTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import top.jpower.core.dbs.tenant.entity.TenantEntity;

/**
 * 人工坐席
 *
 * @author 心飞
 */
@Data
@Table(value = "call_seat")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSeatDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @NotBlank(message = "工号不能为空")
    @Schema(description = "工号，全局唯一")
    private String seatNo;

    @NotBlank(message = "姓名不能为空")
    @Schema(description = "姓名")
    private String name;

    @Schema(description = "租户内逻辑分机号，坐席和客户看到的是这个号")
    private String extension;

    @Schema(description = "Asterisk 物理端点 ID，由租户命名空间生成，非默认租户带 t{tenantCode}_ 前缀")
    private String endpointId;

    @Schema(description = "坐席类型 1:人工 2:手机坐席 3:网页坐席")
    private SeatTypeEnum seatType;

    @Schema(description = "状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理")
    private SeatStatusEnum status;

    @Schema(description = "最大并发通话数")
    private Integer maxConcurrent;

    @Schema(description = "所属组织")
    private Long orgId;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
