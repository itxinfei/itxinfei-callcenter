package com.itxinfei.callcenter.aster.dbs.entity.quality;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.keygen.KeyGenerators;
import cn.hutool.core.date.DatePattern;
import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.callcenter.platform.dbs.entity.TenantEntity;

import java.time.LocalDateTime;

/**
 * 录音质检记录
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Table(value = "call_quality_inspect")
@EqualsAndHashCode(callSuper = true)
public class QualityInspectDO extends TenantEntity {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.flexId)
    @NotNull(groups = Validation.Update.class, message = "质检记录ID 不能为空")
    @Schema(description = "质检记录ID")
    private Long id;

    @Schema(description = "通话记录ID")
    @NotNull(groups = {Validation.Create.class, Validation.Update.class}, message = "通话记录ID 不能为空")
    private Long callId;

    /** 以下通话字段在质检时从 call_info 冗余，避免列表再回表 */
    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "通话时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime callTime;

    @Schema(description = "录音文件ID")
    private String fileId;

    @Schema(description = "服务态度 0-20")
    private Integer scoreService;

    @Schema(description = "业务准确 0-20")
    private Integer scoreBusiness;

    @Schema(description = "沟通规范 0-20")
    private Integer scoreStandard;

    @Schema(description = "情绪控制 0-20")
    private Integer scoreEmotion;

    @Schema(description = "信息记录 0-20")
    private Integer scoreRecord;

    @Schema(description = "总分 0-100，服务端求和")
    private Integer totalScore;

    @Schema(description = "等级 1:优秀 2:合格 3:待改进，服务端按总分计算")
    private Integer level;

    @Schema(description = "质检来源：1 人工，2 自动")
    private Integer source;

    @Schema(description = "质检人")
    private String inspector;

    @Schema(description = "质检意见")
    private String comment;
}
