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
 * 质检抽检明细：一条被抽中的通话，关联自动质检结果与复核结论。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_quality_sample_item")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class QualitySampleItemDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "明细ID")
    private Long id;

    @Schema(description = "抽检任务ID")
    private Long sampleId;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "质检记录ID（未质检通过时为空）")
    private Long inspectId;

    @Schema(description = "复核状态 0待复核 1已复核")
    private Integer status;

    @Schema(description = "复核人")
    private String reviewer;

    @Schema(description = "复核时间")
    private Date reviewTime;

    @Schema(description = "复核意见")
    private String reviewComment;
}
