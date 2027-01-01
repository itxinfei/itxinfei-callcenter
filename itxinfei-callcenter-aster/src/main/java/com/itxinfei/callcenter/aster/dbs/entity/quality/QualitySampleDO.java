package com.itxinfei.callcenter.aster.dbs.entity.quality;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.util.Date;

/**
 * 质检抽检任务：按时间范围与比例从已接通通话里随机抽取，逐条自动质检并生成复核明细。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_quality_sample")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class QualitySampleDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "任务ID")
    private Long id;

    @Schema(description = "任务名称")
    private String name;

    @Schema(description = "抽检比例 1-100（百分比）")
    private Integer ratio;

    @Schema(description = "抽检通话起始时间")
    private Date beginTime;

    @Schema(description = "抽检通话结束时间")
    private Date endTime;

    @Schema(description = "状态 0待执行 1已执行")
    private Integer status;

    @Schema(description = "抽取通话条数")
    private Integer totalCount;

    @Schema(description = "成功质检条数")
    private Integer successCount;

    @Schema(description = "备注")
    private String remark;
}
