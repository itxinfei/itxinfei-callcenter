package com.itxinfei.callcenter.aster.dbs.entity.quality;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import cn.hutool.core.date.DatePattern;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.time.LocalDateTime;

/**
 * 质检申诉：坐席对质检结果不认可时发起，由质检主管复核；
 * 通过后可以顺带修正总分（改判），原评分留痕在回复里说明。
 *
 * <p>一条质检记录同一时刻最多一条未删除申诉，避免重复申诉来回拉扯。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_quality_appeal")
@EqualsAndHashCode(callSuper = true)
public class QualityAppealDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @Schema(description = "申诉ID")
    private Long id;

    @NotNull(groups = Validation.Create.class, message = "质检记录ID 不能为空")
    @Schema(description = "质检记录ID")
    private Long inspectId;

    /** 以下字段在提交时从 call_quality_inspect 冗余快照，列表不用回表 */
    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "申诉前总分")
    private Integer originalScore;

    @Schema(description = "申诉状态：1 待处理，2 已通过，3 已驳回")
    private Integer status;

    @Schema(description = "申诉理由")
    private String reason;

    @Schema(description = "复核回复")
    private String reply;

    @Schema(description = "复核后修正总分（0-100），通过且填写时生效；为空表示只确认不改动原评分")
    private Integer revisedScore;

    @Schema(description = "复核时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime reviewTime;

    @Schema(description = "复核人")
    private String reviewer;
}
