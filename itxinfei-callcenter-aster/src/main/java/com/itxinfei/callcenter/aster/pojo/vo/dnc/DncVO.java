package com.itxinfei.callcenter.aster.pojo.vo.dnc;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.DncSourceEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 禁呼名单（DNC）出参（分页与详情共用）。
 *
 * <p>DEC-17：{@code GET /dnc/page}、{@code GET /dnc/{id}} 原来直接返回 {@code CallDncDO}，
 * 基类内部字段一并外泄；本 VO 只保留页面要用的字段与 {@code createTime}。</p>
 *
 * <p>号码不做掩码：禁呼名单是运营数据不是凭据，管理端需要看到完整号码才能核对与导入比对；
 * 日志侧的脱敏口径（{@code PhoneMasker}）不受影响。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "禁呼名单")
public class DncVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "名单ID")
    private Long id;

    @Schema(description = "被禁呼号码，统一为纯数字")
    private String phone;

    @Schema(description = "来源 1:手动录入 2:通话标记拉黑 3:名单导入")
    private DncSourceEnum source;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
