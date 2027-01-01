package com.itxinfei.callcenter.aster.pojo.vo.quality;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 录音质检记录出参（分页、详情、AI 质检共用）。
 *
 * <p>DEC-17：{@code /quality/page}、{@code /quality/{id}}、{@code /quality/auto/{callId}} 原来直接返回
 * {@code QualityInspectDO}，基类内部字段一并外泄；本 VO 只保留页面要用的业务字段与 {@code createTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "录音质检记录")
public class QualityInspectVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "质检记录ID")
    private Long id;

    @Schema(description = "通话记录ID")
    private Long callId;

    @Schema(description = "客户号码")
    private String phone;

    @Schema(description = "分机号")
    private String extension;

    @Schema(description = "通话时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime callTime;

    @Schema(description = "录音文件ID")
    private String fileId;

    @Schema(description = "服务态度得分")
    private Integer scoreService;

    @Schema(description = "业务准确得分")
    private Integer scoreBusiness;

    @Schema(description = "沟通规范得分")
    private Integer scoreStandard;

    @Schema(description = "情绪控制得分")
    private Integer scoreEmotion;

    @Schema(description = "信息记录得分")
    private Integer scoreRecord;

    @Schema(description = "总分")
    private Integer totalScore;

    @Schema(description = "等级 1优秀 2合格 3待改进")
    private Integer level;

    @Schema(description = "质检来源：1 人工，2 自动")
    private Integer source;

    @Schema(description = "质检人")
    private String inspector;

    @Schema(description = "质检意见")
    private String comment;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
