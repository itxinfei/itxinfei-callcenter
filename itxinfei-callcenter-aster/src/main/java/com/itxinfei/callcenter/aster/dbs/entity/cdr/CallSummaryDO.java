package com.itxinfei.callcenter.aster.dbs.entity.cdr;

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
 * AI 通话摘要：挂机后按轮次文本生成，一通电话一份。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_summary")
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class CallSummaryDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "摘要ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "AI 摘要正文")
    private String summary;

    @Schema(description = "意向等级 A高/B中/C低/N无意向或未识别")
    private String intentLevel;

    @Schema(description = "意向标签文案")
    private String intentLabel;

    @Schema(description = "判定依据")
    private String reason;

    @Schema(description = "生成所用模型标识")
    private String modelName;
}
