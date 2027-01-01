package com.itxinfei.callcenter.aster.dbs.entity.skill;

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
 * 坐席-技能组关系
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_seat_skill")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSeatSkillDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "坐席ID")
    private Long seatId;

    @Schema(description = "技能组ID")
    private Long skillId;

    @Schema(description = "技能等级，数值越大越优先")
    private Integer level;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
