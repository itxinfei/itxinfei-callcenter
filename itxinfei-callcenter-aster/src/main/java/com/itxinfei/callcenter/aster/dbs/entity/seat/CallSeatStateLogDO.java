package com.itxinfei.callcenter.aster.dbs.entity.seat;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.time.LocalDateTime;

/**
 * 坐席状态流水。
 *
 * <p>每次坐席状态变更写一段区间，工时报表（在线 / 通话 / 示忙 / 占用率）按段聚合。
 * 与 {@link CallSeatDO} 的 status 分工：那边是「现在什么状态」，这边是「历史各状态各持续多久」。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_seat_state_log")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSeatStateLogDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "坐席工号，冗余便于直查")
    private String seatNo;

    @Schema(description = "本段状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理")
    private Integer status;

    @Schema(description = "进入该状态的时刻")
    private LocalDateTime beginTime;

    @Schema(description = "离开该状态的时刻；为空表示当前仍在该状态")
    private LocalDateTime endTime;

    @Schema(description = "段时长（秒），关闭时回写")
    private Integer durationSeconds;
}
